package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteOrder
import kotlin.concurrent.thread
import kotlin.math.min

/**
 * Decodes user-selected audio files (MP3/WAV/M4A/AAC) via MediaExtractor + MediaCodec
 * into a lock-free ring buffer sampled at 48kHz stereo for Channel 3 playback.
 */
class BackingTrackDecoder(private val context: Context, private val targetSampleRate: Int = 48000) {
    private val ringSize = targetSampleRate * 2 * 4 // 4 seconds stereo buffer
    private val ringBuffer = FloatArray(ringSize)

    @Volatile
    private var writePos = 0

    @Volatile
    private var readPos = 0

    @Volatile
    private var running = false

    @Volatile
    var isPlaying = false
        private set

    private var decodeThread: Thread? = null

    fun startFromUri(uri: Uri, onStopped: () -> Unit) {
        stop()
        running = true
        isPlaying = true
        writePos = 0
        readPos = 0

        decodeThread = thread(start = true, name = "BackingTrackDecoder", isDaemon = true) {
            val extractor = MediaExtractor()
            var codec: MediaCodec? = null
            try {
                extractor.setDataSource(context, uri, null)
                var audioTrackIdx = -1
                var format: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val f = extractor.getTrackFormat(i)
                    val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
                    if (mime.startsWith("audio/")) {
                        audioTrackIdx = i
                        format = f
                        break
                    }
                }
                if (audioTrackIdx < 0 || format == null) {
                    stop()
                    onStopped()
                    return@thread
                }

                extractor.selectTrack(audioTrackIdx)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: return@thread
                var srcChannels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                var srcSampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)

                codec = MediaCodec.createDecoderByType(mime).apply {
                    configure(format, null, null, 0)
                    start()
                }

                val info = MediaCodec.BufferInfo()
                var sawInputEos = false
                var sawOutputEos = false

                while (running && !sawOutputEos) {
                    if (!sawInputEos) {
                        val inIdx = codec.dequeueInputBuffer(10_000)
                        if (inIdx >= 0) {
                            val buf = codec.getInputBuffer(inIdx)
                            if (buf != null) {
                                val sampleSize = extractor.readSampleData(buf, 0)
                                if (sampleSize < 0) {
                                    codec.queueInputBuffer(
                                        inIdx, 0, 0, 0L,
                                        MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                    )
                                    sawInputEos = true
                                } else {
                                    codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                                    extractor.advance()
                                }
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                    if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        val newFmt = codec.outputFormat
                        if (newFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            srcChannels = newFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                        if (newFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            srcSampleRate = newFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                    } else if (outIdx >= 0) {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val shorts = ShortArray(shortBuf.remaining())
                            shortBuf.get(shorts)
                            pushResampledStereo(shorts, srcChannels, srcSampleRate)
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            // Loop smoothly for continuous backing practice
                            extractor.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                            codec.flush()
                            sawInputEos = false
                            sawOutputEos = false
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                try {
                    codec?.stop()
                    codec?.release()
                } catch (_: Exception) {
                }
                try {
                    extractor.release()
                } catch (_: Exception) {
                }
                isPlaying = false
                onStopped()
            }
        }
    }

    private fun pushResampledStereo(shorts: ShortArray, channels: Int, srcRate: Int) {
        val frameCount = shorts.size / channels.coerceAtLeast(1)
        if (frameCount <= 0) return

        val ratio = srcRate.toDouble() / targetSampleRate.toDouble()
        val outFrames = (frameCount / ratio).toInt().coerceAtLeast(1)

        var outIdx = 0
        while (outIdx < outFrames && running) {
            val freeSpace = ringSize - availableToRead() - 2
            if (freeSpace < 2) {
                Thread.sleep(5)
                continue
            }
            val srcPos = min((outIdx * ratio).toInt(), frameCount - 1)
            val base = srcPos * channels
            val l = shorts[base] / 32768f
            val r = if (channels >= 2) shorts[base + 1] / 32768f else l

            ringBuffer[writePos] = l
            ringBuffer[(writePos + 1) % ringSize] = r
            writePos = (writePos + 2) % ringSize
            outIdx++
        }
    }

    private fun availableToRead(): Int {
        val w = writePos
        val r = readPos
        val diff = w - r
        return if (diff >= 0) diff else ringSize + diff
    }

    var outLeft: Float = 0f
        private set
    var outRight: Float = 0f
        private set

    fun readStereoFrame(): Boolean {
        if (!isPlaying) {
            outLeft = 0f
            outRight = 0f
            return false
        }
        val r = readPos
        val w = writePos
        val avail = if (w >= r) w - r else ringSize + (w - r)
        if (avail < 2) {
            outLeft = 0f
            outRight = 0f
            return false
        }
        outLeft = ringBuffer[r]
        val nextR = if (r + 1 >= ringSize) 0 else r + 1
        outRight = ringBuffer[nextR]
        readPos = if (nextR + 1 >= ringSize) 0 else nextR + 1
        return true
    }

    fun stop() {
        running = false
        isPlaying = false
        outLeft = 0f
        outRight = 0f
        decodeThread?.interrupt()
        decodeThread = null
        writePos = 0
        readPos = 0
    }
}

package com.example.audio

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class WavRecorder(private val context: Context, private val sampleRate: Int = 48000) {
    private var outputStream: OutputStream? = null
    private var tempFile: File? = null
    private var mediaUri: Uri? = null
    private var currentFileName: String = ""
    private var totalAudioBytes: Long = 0L

    private val writeLock = Any()
    private var pcmByteScratch = ByteArray(0)

    @Volatile
    var isRecording: Boolean = false
        private set

    fun startRecording(): Boolean = synchronized(writeLock) {
        if (isRecording) return true
        return try {
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            currentFileName = "mixLIVE_Master_$timestamp.wav"
            totalAudioBytes = 0L

            // Write to app cache first so we can cleanly patch RIFF header sizes, then publish to MediaStore
            val file = File(context.cacheDir, currentFileName)
            tempFile = file
            outputStream = BufferedOutputStream(FileOutputStream(file)).apply {
                write(createWavHeader(0L))
            }
            isRecording = true
            true
        } catch (e: Exception) {
            isRecording = false
            false
        }
    }

    fun writeStereoSamples(interleavedPcm: ShortArray, sampleCount: Int) {
        if (!isRecording) return
        synchronized(writeLock) {
            if (!isRecording) return
            val stream = outputStream ?: return
            try {
                val neededBytes = sampleCount * 2
                if (pcmByteScratch.size < neededBytes) {
                    pcmByteScratch = ByteArray(neededBytes)
                }
                for (i in 0 until sampleCount) {
                    val sample = interleavedPcm[i].toInt()
                    pcmByteScratch[i * 2] = (sample and 0xFF).toByte()
                    pcmByteScratch[i * 2 + 1] = ((sample ushr 8) and 0xFF).toByte()
                }
                stream.write(pcmByteScratch, 0, neededBytes)
                totalAudioBytes += neededBytes
            } catch (_: Exception) {
            }
        }
    }

    fun stopRecording(): Pair<String?, Uri?> = synchronized(writeLock) {
        if (!isRecording) return null to null
        isRecording = false
        try {
            outputStream?.flush()
            outputStream?.close()
            outputStream = null

            val file = tempFile ?: return null to null
            // Patch WAV RIFF and data chunk sizes
            RandomAccessFile(file, "rw").use { raf ->
                raf.seek(0)
                raf.write(createWavHeader(totalAudioBytes))
            }

            // Export cleanly to Music/mixLIVE via MediaStore (zero storage permissions on API 29+)
            val uri = publishToMediaStore(file, currentFileName)
            mediaUri = uri
            return currentFileName to uri
        } catch (_: Exception) {
            tempFile?.delete()
            return null to null
        } finally {
            tempFile = null
        }
    }

    private fun publishToMediaStore(sourceFile: File, fileName: String): Uri? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
                    put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/mixLIVE")
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        sourceFile.inputStream().use { input -> input.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
                sourceFile.delete()
                uri
            } else {
                val outDir = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "mixLIVE")
                outDir.mkdirs()
                val dest = File(outDir, fileName)
                sourceFile.copyTo(dest, overwrite = true)
                sourceFile.delete()
                Uri.fromFile(dest)
            }
        } catch (_: Exception) {
            Uri.fromFile(sourceFile)
        }
    }

    private fun createWavHeader(audioDataLen: Long): ByteArray {
        val channels = 2
        val bitsPerSample = 16
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val totalDataLen = audioDataLen + 36

        val buffer = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("RIFF".toByteArray(Charsets.US_ASCII))
        buffer.putInt(totalDataLen.toInt())
        buffer.put("WAVE".toByteArray(Charsets.US_ASCII))
        buffer.put("fmt ".toByteArray(Charsets.US_ASCII))
        buffer.putInt(16) // PCM subchunk size
        buffer.putShort(1.toShort()) // AudioFormat = 1 (PCM)
        buffer.putShort(channels.toShort())
        buffer.putInt(sampleRate)
        buffer.putInt(byteRate)
        buffer.putShort(blockAlign.toShort())
        buffer.putShort(bitsPerSample.toShort())
        buffer.put("data".toByteArray(Charsets.US_ASCII))
        buffer.putInt(audioDataLen.toInt())
        return buffer.array()
    }
}

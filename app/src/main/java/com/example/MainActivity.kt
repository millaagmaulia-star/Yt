package com.example

import android.Manifest
import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.AudioManager
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import com.example.audio.MediaCaptureForegroundService
import com.example.audio.MediaProjectionBridge
import com.example.ui.MixLiveScreen
import com.example.ui.theme.MixLiveTheme
import com.example.viewmodel.MixerViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: MixerViewModel by viewModels()
    private var pendingYoutubeCapture = false

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onMicPermissionResult(granted)
        if (granted && pendingYoutubeCapture) {
            pendingYoutubeCapture = false
            launchSystemAudioCapture()
        } else {
            pendingYoutubeCapture = false
        }
    }

    private val mediaProjectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaProjectionBridge.onProjectionReady = { projection ->
                    runOnUiThread {
                        if (projection != null) {
                            viewModel.onMediaProjectionGranted(projection)
                        } else {
                            viewModel.showBanner("System audio capture unavailable on this device")
                        }
                    }
                }
                val serviceIntent = Intent(this, MediaCaptureForegroundService::class.java).apply {
                    putExtra(MediaCaptureForegroundService.EXTRA_RESULT_CODE, result.resultCode)
                    putExtra(MediaCaptureForegroundService.EXTRA_DATA, result.data)
                }
                ContextCompat.startForegroundService(this, serviceIntent)
            } else {
                viewModel.showBanner("System audio capture requires Android 10+")
            }
        } else {
            stopService(Intent(this, MediaCaptureForegroundService::class.java))
            viewModel.showBanner("YouTube/system audio capture cancelled")
        }
    }

    private val pickAudioTrackLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = queryDisplayName(uri) ?: "AUDIO TRACK"
            viewModel.loadBackingTrack(uri, name)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        volumeControlStream = AudioManager.STREAM_MUSIC

        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.startAudioEngineIfReady(hasMic)
        if (!hasMic) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }

        setContent {
            MixLiveTheme {
                MixLiveScreen(
                    viewModel = viewModel,
                    onRequestMicPermission = {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onRequestYoutubeCapture = {
                        launchSystemAudioCapture()
                    },
                    onRequestPickTrack = {
                        pickAudioTrackLauncher.launch(arrayOf("audio/*"))
                    },
                    onEnterSystemPip = {
                        enterMixerPictureInPicture()
                    }
                )
            }
        }
    }

    private fun launchSystemAudioCapture() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            viewModel.showBanner("System audio capture requires Android 10+. Use LOAD MP3 for backing tracks.")
            return
        }
        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            pendingYoutubeCapture = true
            viewModel.showBanner("Izinkan mikrofon terlebih dahulu agar tangkapan audio YouTube aktif")
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            mgr.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
        } else {
            mgr.createScreenCaptureIntent()
        }
        mediaProjectionLauncher.launch(intent)
    }

    private fun enterMixerPictureInPicture() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(4, 3))
                .build()
            enterPictureInPictureMode(params)
        } else {
            viewModel.showBanner("System PiP unavailable; using Floating Mini Rack")
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        viewModel.setInPipMode(isInPictureInPictureMode)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshAudioRouting()
    }

    override fun onDestroy() {
        MediaProjectionBridge.onProjectionReady = null
        if (isFinishing) {
            stopService(Intent(this, MediaCaptureForegroundService::class.java))
        }
        super.onDestroy()
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }
}

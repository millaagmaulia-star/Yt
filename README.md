# mixLIVE — Professional 3D Studio Audio Mixer

**mixLIVE** is a portrait-first Android studio audio mixer built with Kotlin and Jetpack Compose, featuring a realistic 3D brushed-steel hardware console UI, real-time 48kHz DSP audio processing, USB OTG soundcard dual-channel routing, system audio capture, WAV master recording, and Picture-in-Picture floating mini-rack control.

## Features

### 1. Skeuomorphic 3D Studio Console UI
- **Backlit Studio LCD Header**: Displays the active scene (`CURRENT SCENE: POP STUDIO`), left/right scene switcher arrows, and live **USB OTG CONNECTED** status LED.
- **Physical Master Header Controls**: Illuminated **REC** (WAV recording with live timer), **PRESETS** (save/load custom knob configurations), and **FLOAT** (Floating Mini Rack & Picture-in-Picture).
- **4 Vertical Channel Strips + Master Output**:
  - **CH 1: KARAOKE (Mic 1 / USB OTG Left)** & **CH 2: NGOBROL (Mic 2 / USB OTG Right)**: Red `GAIN`, 3-Band EQ (`HIGH`, `MID`, `LOW`), `N.GATE` (Noise Gate), `HPF 80` (80Hz Low-Cut), `COMP` + `GR` Gain Reduction LED, glowing violet `REVERB` & `ECHO FX`, `DE-ESS`, `PAN` (L/R), `MUTE`, `SOLO`, precision vertical fader, and 60fps LED VU meter.
  - **CH 3: YOUTUBE**: `CAPTURE YT` button using Android `MediaProjection` + `AudioPlaybackCaptureConfiguration` to capture internal playback audio in real time, plus `LOAD MP3` via Storage Access Framework for local karaoke tracks, with `GAIN`, 3-Band EQ, `MUTE`, `SOLO`, fader, and VU meter.
  - **CH 4: SUB-MIX 1+2+3**: Sums Channels 1, 2, and 3 through a `300Hz -3dB` anti-boxiness filter, 3-Band EQ, bus compressor (`GR` LED), and **Sidechain Auto-Ducking** (`SIDECHAIN` knob + `SC ON` blue LED) that automatically lowers YouTube/music volume while vocals are active.
  - **MAIN (Master Output)**: Stereo `-46dB` to `0dB` LED VU meters, **Master Limiter** (`THRESH` knob + `LIM` LED), **WARMTH** (analog tube saturation + 11kHz Air Band `+2.5dB`), **D.MONITOR** physical toggle switch, and Master fader.

### 2. Real-Time 48kHz Kotlin DSP Engine
- Raw studio audio capture via `AudioRecord` (`UNPROCESSED` / `VOICE_RECOGNITION` to bypass OS AGC/noise suppression) with automatic stereo USB OTG Left/Right splitting.
- Zero-allocation Direct Form II Transposed Biquad filters, noise gate, dynamic 6.5kHz De-Esser, 4:1 vocal/bus compressors, 20:1 brickwall master limiter, algorithmic Schroeder Reverb + Stereo Echo delay, and soft-clipping tube harmonic exciter.
- Master stereo recording exported as standard 16-bit 48kHz `.wav` files to `Music/mixLIVE/`.

### 3. Floating Mini Rack & Picture-in-Picture (PiP)
- Tap **FLOAT** to open the draggable **Mini Rack Mixer** overlay with 4 channel faders, Master fader, quick `MUTE` buttons, `SC ON`, and `REC`.
- Tap **SYS PiP** inside the floating rack to switch into Android native Picture-in-Picture mode while using YouTube or other apps.

## Setup & Installation
1. Open the project in Android Studio or build with Gradle (`minSdk 24`, `targetSdk 36`).
2. Run `gradle :app:assembleDebug` or launch on an Android device.
3. Grant Microphone permission when prompted for live vocal/USB OTG DSP processing.
4. Connect a USB OTG audio interface (optional) and tap **D.MON** ON when wearing headphones to monitor the processed mix in real time.

## GitHub Actions CI/CD
Repository ini dilengkapi workflow otomatis pada `.github/workflows/android-build.yml`. Setiap kali Anda melakukan `push` ke GitHub (atau menjalankan manual lewat tab **Actions**):
- Memulihkan `debug.keystore` dari `debug.keystore.base64`.
- Menjalankan unit test mesin DSP (`MixerDspUnitTest`).
- Mem-build file `app-debug.apk` dan mengunggahnya sebagai artifact **mixLIVE-debug-apk** yang siap diunduh langsung dari tab **Actions** GitHub.

# VortexPlayer 🎬⚡

**Universal All-Format Pro Video Player for Android (Kotlin + Jetpack Compose + libmpv/FFmpeg)**

VortexPlayer dirancang untuk melampaui keterbatasan pemutar video konvensional seperti VLC dan player bawaan Android — memadukan kekuatan mesin native **libmpv + FFmpeg + libass** dengan antarmuka **Material 3 Obsidian Cinema** berbasis **Jetpack Compose**.

---

## ✨ Fitur Unggulan (Melampaui VLC)

### 1. Mesin Universal Semua Ekstensi & Codec (`libmpv + FFmpeg`)
- **35+ Ekstensi Video & Container**: `MP4`, `MKV`, `AVI`, `FLV`, `F4V`, `WMV`, `ASF`, `MOV`, `WEBM`, `TS`, `M2TS`, `MTS`, `3GP`, `3G2`, `RMVB`, `RM`, `VOB`, `OGV`, `OGM`, `MPG`, `MPEG`, `DIVX`, `XVID`, `MXF`, `WTV`, `ISO`, `DV`, `M4V`, dll.
- **Codec Modern & Lawas**: `HEVC (H.265) 10-bit`, `AV1`, `VP9`, `H.264/AVC`, `MPEG-2`, `MPEG-4/DivX`, `RealVideo`, `FLV1`, `AC3`, `E-AC3`, `DTS`, `TrueHD`, `FLAC`, `Opus`, `AAC`.
- **Hybrid Decoder Pipeline**: Beralih instan antar **`HW+` (Zero-Copy MediaCodec)**, **`HW` (Hardware + Video Filters)**, dan **`SW` (Multi-Threaded FFmpeg)** dengan 1 ketukan.
- **Deep Scanner + Universal File Picker**: Memindai ekstensi video langka yang sering dilewatkan MediaStore Android, plus tombol **Open Any File** (SAF `*/*`).

### 2. Audio Pro & 10-Band Equalizer DSP
- **Software Volume Boost hingga 200%** langsung dari gesture layar kanan atau panel Audio.
- **10-Band Parametric Equalizer** berbasis filter `FFmpeg lavfi` (32Hz – 16kHz) dengan preset *Flat*, *Cinema*, *Bass Boost*, *Vocal Clarity*, *Night Mode (Dynamic Range Compression)*, *Live Concert*, dan *Custom*.
- **Multi-Audio Track Switching**, **Audio Sync Delay (±10s)**, dan **Background Audio Playback** (foreground media service).

### 3. Dual Subtitle & Engine ASS/SSA Penuh
- **Dual Subtitles**: Tampilkan 2 subtitle secara bersamaan (Primary + Secondary di atas layar — ideal untuk belajar bahasa!).
- Dukungan penuh subtitle ber-style **ASS / SSA**, **SRT**, **VTT**, **PGS/SUP**, **SUB/IDX**.
- Load subtitle eksternal kapan saja, atur **Sync Delay**, **Ukuran**, **Posisi Vertikal**, dan **ASS Style Override**.

### 4. Video Lab Real-Time & HDR Tone-Mapping
- Pengaturan warna real-time: **Brightness, Contrast, Saturation, Gamma, Hue**.
- **HDR Tone-Mapping Selector**: `Auto`, `BT.2446a`, `Spline`, `Hable Filmic`, `Reinhard`, `Mobius`, `Clip`.
- **GPU Debanding** (menghilangkan garis gradasi 8-bit), **Deinterlacing** (untuk siaran `.ts`/DVD `.vob`), **Horizontal Mirror**, **Vertical Flip**, dan **Rotasi 0°/90°/180°/270°**.

### 5. Kontrol Sinematik & Telemetry HUD
- **Pro Gestures**: Geser kiri (Brightness), geser kanan (Volume 0–200%), geser horizontal (Precision Scrubbing), double-tap kiri/kanan (±5/10/15/30s), **Long-Press (Instant 2.0x Boost Speed)**, dan Screen Lock.
- **Kecepatan 0.25x – 4.0x** dengan pitch correction.
- **A-B Loop Presisi**, **Frame-by-Frame Stepping (`-1 / +1 frame`)**, **Embedded Chapters (MKV/MP4)**, **Screenshot PNG Instan** ke galeri `Pictures/VortexPlayer/`.
- **Live Codec & Telemetry HUD**: Bitrate real-time, FPS aktual, pixel format, hwdec status, A/V sync offset, dropped frames, dan buffer cache.
- **Picture-in-Picture (PiP)** otomatis + **Sleep Timer** + **Auto-Resume Playback**.
- **Network & IPTV Stream Player**: `HLS (.m3u8)`, `DASH (.mpd)`, `RTSP`, `RTMP/RTMPS`, `HTTP/HTTPS`, `UDP/RTP`, `SMB`, `FTP`.

---

## 🛠️ Tech Stack
- **Language**: Kotlin 2.3
- **UI**: Jetpack Compose + Material 3
- **Core Playback Engine**: [`dev.jdtech.mpv:libmpv`](https://github.com/jarnedemeulemeester/libmpv-android) (libmpv + FFmpeg + libass + MediaCodec)
- **Min SDK**: Android 8.0 (API 26) | **Target SDK**: Android 16 (API 36) | **Compile SDK**: API 37
- **ABI Support**: `arm64-v8a`, `armeabi-v7a`, `x86_64`

---

## 📦 Build dari Source

```bash
# Jalankan unit tests
./gradlew testDebugUnitTest

# Build APK (Debug & Release)
./gradlew assembleDebug assembleRelease
```

Hasil APK tersedia di:
- `app/build/outputs/apk/release/app-release.apk`
- `app/build/outputs/apk/debug/app-debug.apk`
- Atau unduh langsung APK siap instal di halaman **[GitHub Releases](../../releases)**!

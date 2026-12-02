# One3 Player (Android Native — Media3 + 64-bit Float DSP)

Universal Video & Hi-Res Audio Player built with Kotlin, Jetpack Compose (AMOLED Black + Liquid Glass UI), AndroidX Media3 (ExoPlayer), and a custom 64-bit floating-point DSP engine.

## Highlights
- **Zero-Distortion Hi-Res & LHDC 5.0 Engine**: 64-bit double-precision internal DSP + Poweramp-style Auto-Headroom (-6 dB No-DVC compensation) + Soft-Knee Peak Limiter (-0.35 dBFS ceiling) + 20 Hz Subsonic filter + 32-bit Float AudioSink.
- **Equalizer & Tone**: 10-band graphic/parametric EQ + dedicated Low-Shelf Bass & High-Shelf Treble with tunable cutoff frequencies + 10 curated presets.
- **Surround Sound (3D + StereoX)**: Mid/Side soundstage widener + phase-safe Haas binaural virtual surround + L/R Balance + Android Spatializer awareness.
- **Studio Reverb Engine**: 64-bit sample-rate scaled Freeverb (44.1 / 48 / 96 / 192 kHz) with Room Size, Damping, Wet/Dry Mix, Stereo Width, and 7 presets.
- **All Formats**: MP4, MKV, WebM, MOV, AVI, FLV, 3GP, FLAC, WAV, ALAC, MP3, Opus, OGG, AAC, plus embedded & external SRT/VTT/ASS subtitles.
- **Automatic Version Updates**: Every push to GitHub automatically increments `versionCode` and `versionName` via `version.properties` + `.github/workflows/android-build.yml`.

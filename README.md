# VideoGenApp
Scene image + voiceover script -> Video (Android, Jetpack Compose)

## Run
1. Android Studio > Open > ei folder
2. Gradle Sync
3. Emulator / Phone e Run

## How it works
- Scene add koro: script + image (optional) + language (auto/bn/hi/en)
- Generate: TTS diye voice banay (cache .wav), tarpor MediaCodec diye image theke video banay, subtitle + logo overlay dey
- History sidebar e save hoy, video Movies/ folder e save hoy

## Production upgrade (audio sync perfect korte)
FFmpeg-kit add koro:
implementation("com.arthenica:ffmpeg-kit-full:6.0-2")
Tarpor: ffmpeg -i video.mp4 -i audio.wav -c:v copy -shortest final.mp4

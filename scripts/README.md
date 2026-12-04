# ExambroDX Manim intro

The canonical intro scene lives in `scripts/exambrodx_intro.py`. It reuses the
current Android launcher foreground artwork and the approved tagline:

> ExambroDX - Orang Bodoh belum tentu Bodoh

## Purpose and runtime boundary

Manim is a production-time media generator only. The rendered MP4 is intended
for review, presentations, and release material. It is not bundled into the
Android application, does not run during an exam, and does not add Python or
Manim dependencies to the Android runtime.

The native Android launcher icon remains the app's launch identity. Do not
replace it with a video splash or force the Manim animation to play on every
launch.

## Local render

Install FFmpeg, Cairo, Pango, and the required development headers, then run:

```bash
python -m pip install -r scripts/requirements-manim.txt
manim -qm --format=mp4 --media_dir media scripts/exambrodx_intro.py ExambroDXIntro
```

The expected output is:

```text
media/videos/exambrodx_intro/720p30/ExambroDXIntro.mp4
```

## CI

The `Manim Intro Render` workflow renders the scene, validates that the MP4
contains a video stream, prints codec/resolution/frame-rate/duration metadata,
and uploads the result as a 14-day artifact.

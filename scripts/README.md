# ExambroDX Manim intro

The canonical animated intro scene lives in `scripts/exambrodx_intro.py`.
It uses the current Android launcher foreground artwork and presents:

- Product name: **EXAMBRODX**
- Description: **Exams to be Safe**
- An animated logo reveal, orbiting accents, title/subtitle reveal, and a restrained technical-grid background
- Original generated sound effects synchronized with the reveal

The repository tagline is intentionally excluded from the intro video.

## Purpose and runtime boundary

Manim is a production-time media generator only. The rendered MP4 is intended
for review, presentations, and release material. It is not bundled into the
Android application, does not run during an exam, and does not add Python or
Manim dependencies to the Android runtime.

The native Android launcher icon remains the app's launch identity. Do not
replace it with a video splash or force the Manim animation to play on every
launch.

## Original audio

`scripts/generate_intro_sfx.py` creates a short, original PCM WAV sequence
using only Python's standard library. It synthesizes the sound effects from
oscillators and shaped noise; it downloads no samples and uses no third-party
music or audio assets. The WAV is generated under `media/audio/` at build
time and is not committed.

## Local render

Install FFmpeg, Cairo, Pango, and the required development headers, then run:

```bash
python -m pip install -r scripts/requirements-manim.txt
python scripts/generate_intro_sfx.py
manim -qm --format=mp4 --media_dir media scripts/exambrodx_intro.py ExambroDXIntro
```

The expected output is:

```text
media/videos/exambrodx_intro/720p30/ExambroDXIntro.mp4
```

## CI

The `Manim Intro Render` workflow generates the WAV, checks Python syntax,
renders the scene, validates the MP4 dimensions and both video/audio streams,
prints media metadata, and uploads the MP4 as a 14-day artifact.

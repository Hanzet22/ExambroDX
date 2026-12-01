# ExambroDX intro animation

The branded showcase animation is authored in Manim Community Edition and reuses the supplied logo at `assets/branding/exambrodx-logo.png`.

## Local render

Install Manim's system dependencies (FFmpeg, Cairo, Pango and development headers), then run:

```bash
python -m pip install -r animation/requirements.txt
manim -qm --format=mp4 animation/exambrodx_intro.py ExambroDXIntro
```

GitHub Actions renders the scene and uploads the MP4 as an artifact.

## Android integration

The MP4 is a review/showcase deliverable, not a video that blocks every app launch. AndroidX SplashScreen supplies the native launch surface and a short native icon exit transition, keeping the exam browser responsive and avoiding forced motion during an active exam.

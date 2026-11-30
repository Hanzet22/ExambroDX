# Optional media and maintenance scripts

## ExambroDX Manim intro

The Manim intro is a standalone media-generation source. It is not part of the Android runtime.

Install Manim Community Edition in a separate Python environment, then run:

```sh
manim -pqh scripts/exambrodx_intro.py ExambroDXIntro
```

Use the generated clip only in onboarding or project presentation surfaces. Do not play it over an active exam page. The Android app does not depend on Python or Manim.

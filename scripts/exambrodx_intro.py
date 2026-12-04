"""ExambroDX branded intro animation.

This is a standalone Manim asset generator. The rendered MP4 is for previews,
presentations, and release material; it is not loaded into the Android exam
runtime and does not add a Manim dependency to the app.
"""
from pathlib import Path

from manim import (
    BLUE_B,
    DOWN,
    LEFT,
    RIGHT,
    UP,
    Create,
    FadeIn,
    FadeOut,
    ImageMobject,
    Line,
    Scene,
    Text,
    Write,
)

ROOT = Path(__file__).resolve().parents[1]
LOGO = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi" / "exambrodx_launcher_foreground.png"


class ExambroDXIntro(Scene):
    """Short branded intro using the current Android launcher artwork."""

    def construct(self):
        if not LOGO.is_file():
            raise FileNotFoundError(f"ExambroDX launcher artwork not found: {LOGO}")

        self.camera.background_color = "#101827"

        logo = ImageMobject(str(LOGO)).set_height(3.55).move_to(UP * 0.95)
        title = Text(
            "EXAMBRODX",
            font="DejaVu Sans",
            weight="BOLD",
            font_size=58,
            color="#F4F7FF",
        ).move_to(DOWN * 1.55)
        tagline = Text(
            "Orang Bodoh belum tentu Bodoh",
            font="DejaVu Sans",
            font_size=29,
            color="#C7D0E0",
        ).next_to(title, DOWN, buff=0.24)
        underline = Line(
            LEFT * 2.25,
            RIGHT * 2.25,
            color=BLUE_B,
            stroke_width=4,
        ).next_to(tagline, DOWN, buff=0.32)

        self.play(FadeIn(logo, scale=0.94), run_time=0.8)
        self.play(Write(title), run_time=0.75)
        self.play(
            FadeIn(tagline, shift=UP * 0.12),
            Create(underline),
            run_time=0.75,
        )
        self.wait(0.8)
        self.play(
            FadeOut(logo),
            FadeOut(title),
            FadeOut(tagline),
            FadeOut(underline),
            run_time=0.5,
        )

"""ExambroDX branded intro render, built with Manim Community Edition."""
from pathlib import Path

from manim import (
    BLACK,
    BLUE_B,
    GREY_B,
    UP,
    DOWN,
    FadeIn,
    FadeOut,
    Group,
    ImageMobject,
    Line,
    Scene,
    Text,
    Write,
    Create,
    LEFT,
    RIGHT,
)

ROOT = Path(__file__).resolve().parents[1]
LOGO = ROOT / "assets" / "branding" / "exambrodx-logo.png"


class ExambroDXIntro(Scene):
    def construct(self):
        self.camera.background_color = BLACK
        logo = ImageMobject(str(LOGO)).set_height(5.35).move_to(UP * 0.55)
        title = (
            Text("EXAMBRODX", font="DejaVu Sans", weight="BOLD", color="#F4F7FF")
            .scale(0.62)
            .move_to(DOWN * 2.35)
        )
        subtitle = (
            Text("NATIVE EXAM BROWSER", font="DejaVu Sans", color=GREY_B)
            .scale(0.27)
            .next_to(title, DOWN, buff=0.18)
        )
        underline = Line(
            LEFT * 1.9, RIGHT * 1.9, color=BLUE_B, stroke_width=3
        ).next_to(subtitle, DOWN, buff=0.24)
        branding = Group(logo, title, subtitle, underline)

        self.play(FadeIn(logo, scale=0.96), run_time=0.85)
        self.play(
            Write(title),
            FadeIn(subtitle, shift=UP * 0.12),
            Create(underline),
            run_time=1.0,
        )
        self.wait(0.65)
        self.play(FadeOut(branding, shift=UP * 0.12), run_time=0.45)

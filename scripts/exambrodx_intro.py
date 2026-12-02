"""Optional ExambroDX intro animation.

Render with:
    manim -pqh scripts/exambrodx_intro.py ExambroDXIntro

This source is a standalone production asset generator. It is not bundled into
the Android application and does not add a runtime dependency to ExambroDX.
"""
from manim import *


class ExambroDXIntro(Scene):
    def construct(self):
        title = Text(
            "ExambroDX",
            font_size=64,
            weight=BOLD,
            color=WHITE,
        )
        subtitle = Text(
            "Focused examination browser",
            font_size=24,
            color=GREY_B,
        )
        mark = RoundedRectangle(
            corner_radius=0.18,
            width=1.15,
            height=1.15,
            stroke_color=BLUE_C,
            stroke_width=5,
        )
        check = VGroup(
            Line(LEFT * 0.22, DOWN * 0.02, color=BLUE_A, stroke_width=7),
            Line(DOWN * 0.02, RIGHT * 0.30 + UP * 0.32,
                 color=BLUE_A, stroke_width=7),
        )
        emblem = VGroup(mark, check).next_to(title, LEFT, buff=0.35)
        lockup = VGroup(emblem, title).move_to(ORIGIN)
        subtitle.next_to(lockup, DOWN, buff=0.28)

        self.camera.background_color = "#101827"
        self.play(
            FadeIn(mark, scale=0.85),
            Create(check),
            Write(title),
            run_time=1.1,
        )
        self.play(FadeIn(subtitle, shift=UP * 0.12), run_time=0.45)
        self.wait(1.0)
        self.play(FadeOut(VGroup(lockup, subtitle)), run_time=0.55)

"""ExambroDX branded intro animation with original generated sound effects.

Manim renders a standalone MP4 for previews and presentation material. It is
not loaded into the Android exam runtime.
"""
from pathlib import Path

from manim import (
    BLUE_B,
    DOWN,
    LEFT,
    RIGHT,
    UP,
    AnimationGroup,
    Create,
    FadeIn,
    FadeOut,
    ImageMobject,
    Line,
    MoveAlongPath,
    ORIGIN,
    Rotate,
    Scene,
    Text,
    Transform,
    Write,
    ease_out_back,
    smooth,
)

ROOT = Path(__file__).resolve().parents[1]
LOGO = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi" / "exambrodx_launcher_foreground.png"
SFX = ROOT / "media" / "audio" / "exambrodx_intro_sfx.wav"


class ExambroDXIntro(Scene):
    """Animated brand reveal with a short original synthesized SFX track."""

    def construct(self):
        if not LOGO.is_file():
            raise FileNotFoundError(f"ExambroDX launcher artwork not found: {LOGO}")
        if not SFX.is_file():
            raise FileNotFoundError(f"Intro SFX not found: {SFX}")

        self.camera.background_color = "#101827"
        self.add_sound(str(SFX), time=0)

        logo = ImageMobject(str(LOGO)).set_height(2.65).move_to(UP * 0.72)
        logo.scale(0.72)
        logo.set_opacity(0)

        title = Text(
            "EXAMBRODX",
            font="DejaVu Sans",
            weight="BOLD",
            font_size=58,
            color="#F4F7FF",
        ).move_to(DOWN * 1.25)

        tagline = Text(
            "Orang Bodoh belum tentu Bodoh",
            font="DejaVu Sans",
            font_size=25,
            color="#C7D0E0",
        ).next_to(title, DOWN, buff=0.22)

        description = Text(
            "Exams to be Safe",
            font="DejaVu Sans",
            font_size=22,
            color="#69B9FF",
        ).next_to(tagline, DOWN, buff=0.2)

        underline = Line(
            LEFT * 2.35,
            RIGHT * 2.35,
            color=BLUE_B,
            stroke_width=4,
        ).next_to(description, DOWN, buff=0.28)

        self.play(
            logo.animate.set_opacity(1).scale(1 / 0.72).shift(DOWN * 0.12),
            run_time=0.9,
            rate_func=ease_out_back,
        )
        self.play(Rotate(logo, angle=0.10), run_time=0.28, rate_func=smooth)
        self.play(
            AnimationGroup(
                Write(title),
                FadeIn(tagline, shift=UP * 0.18),
                lag_ratio=0.25,
            ),
            run_time=1.35,
        )
        self.play(
            FadeIn(description, shift=UP * 0.12),
            Create(underline),
            run_time=0.65,
        )
        self.play(
            logo.animate.shift(UP * 0.08),
            title.animate.scale(1.025),
            run_time=0.35,
            rate_func=smooth,
        )
        self.play(
            logo.animate.shift(DOWN * 0.08),
            title.animate.scale(1 / 1.025),
            run_time=0.35,
            rate_func=smooth,
        )
        self.wait(1.0)
        self.play(
            FadeOut(logo, shift=UP * 0.12),
            FadeOut(title, shift=DOWN * 0.08),
            FadeOut(tagline),
            FadeOut(description),
            FadeOut(underline),
            run_time=0.55,
        )

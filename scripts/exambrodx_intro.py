"""Animated ExambroDX brand intro with an original generated sound-effects track.

Manim renders a standalone MP4 for previews and presentation material. The
video is not loaded into the Android exam runtime.
"""
from pathlib import Path

from manim import (
    BLUE_B,
    DOWN,
    LEFT,
    RIGHT,
    UP,
    AnimationGroup,
    Circle,
    Create,
    Dot,
    FadeIn,
    FadeOut,
    ImageMobject,
    Line,
    ORIGIN,
    Rotate,
    Scene,
    Text,
    VGroup,
    Write,
    ease_out_back,
    smooth,
)

ROOT = Path(__file__).resolve().parents[1]
LOGO = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi" / "exambrodx_launcher_foreground.png"
SFX = ROOT / "media" / "audio" / "exambrodx_intro_sfx.wav"


class ExambroDXIntro(Scene):
    """Kinetic logo reveal with a short, original synthesized SFX sequence."""

    def construct(self):
        if not LOGO.is_file():
            raise FileNotFoundError(f"ExambroDX launcher artwork not found: {LOGO}")
        if not SFX.is_file():
            raise FileNotFoundError(
                f"Intro SFX not found: {SFX}. Run scripts/generate_intro_sfx.py first."
            )

        self.camera.background_color = "#101827"
        self.add_sound(str(SFX), time_offset=0)

        # A subtle orbit gives the logo reveal motion without overwhelming the mark.
        logo = ImageMobject(str(LOGO)).set_height(2.25).move_to(UP * 0.55)
        logo.scale(0.38)

        ring = Circle(radius=1.48, color="#315B85", stroke_width=3)
        ring.move_to(UP * 0.55)
        orbit_dots = VGroup(
            Dot(point=UP * 2.03 + UP * 0.55, radius=0.055, color="#69B9FF"),
            Dot(point=RIGHT * 1.48 + UP * 0.55, radius=0.04, color="#A5D8FF"),
            Dot(point=DOWN * 0.93 + UP * 0.55, radius=0.05, color="#69B9FF"),
        )

        title = Text(
            "EXAMBRODX",
            font="DejaVu Sans",
            weight="BOLD",
            font_size=58,
            color="#F4F7FF",
        ).move_to(DOWN * 1.42)

        description = Text(
            "Exams to be Safe",
            font="DejaVu Sans",
            font_size=25,
            color="#69B9FF",
        ).next_to(title, DOWN, buff=0.24)

        underline = Line(
            LEFT * 2.3,
            RIGHT * 2.3,
            color=BLUE_B,
            stroke_width=4,
        ).next_to(description, DOWN, buff=0.30)

        self.play(
            FadeIn(logo, scale=0.38),
            Create(ring),
            run_time=0.95,
            rate_func=ease_out_back,
        )
        self.play(
            FadeIn(orbit_dots, scale=0.4),
            logo.animate.scale(1.10),
            run_time=0.42,
            rate_func=smooth,
        )
        self.play(
            Rotate(orbit_dots, angle=1.15, about_point=ring.get_center()),
            run_time=0.48,
            rate_func=smooth,
        )
        self.play(
            AnimationGroup(
                Write(title),
                FadeIn(description, shift=UP * 0.22),
                lag_ratio=0.28,
            ),
            run_time=1.35,
        )
        self.play(
            Create(underline),
            logo.animate.shift(UP * 0.10),
            ring.animate.scale(1.045),
            run_time=0.55,
            rate_func=smooth,
        )
        self.play(
            logo.animate.shift(DOWN * 0.10),
            ring.animate.scale(1 / 1.045),
            title.animate.scale(1.025),
            run_time=0.38,
            rate_func=smooth,
        )
        self.play(
            title.animate.scale(1 / 1.025),
            orbit_dots.animate.set_opacity(0.45),
            run_time=0.28,
            rate_func=smooth,
        )
        self.wait(1.0)
        self.play(
            FadeOut(VGroup(logo, ring, orbit_dots, title, description, underline), shift=UP * 0.12),
            run_time=0.65,
        )

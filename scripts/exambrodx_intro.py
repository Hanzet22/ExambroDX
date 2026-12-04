"""Animated ExambroDX brand intro with an original generated SFX track.

Manim is a production-time renderer. The resulting MP4 is for previews,
presentations, and release material; it is not part of the Android exam runtime.
"""
from pathlib import Path

from manim import (
    BLUE_B,
    DOWN,
    LEFT,
    PI,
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
    Rectangle,
    Rotate,
    Scene,
    Text,
    VGroup,
    Write,
    smooth,
)

ROOT = Path(__file__).resolve().parents[1]
LOGO = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi" / "exambrodx_launcher_foreground.png"
SFX = ROOT / "media" / "audio" / "exambrodx_intro_sfx.wav"

BG = "#101827"
BLUE = "#69B9FF"
PALE_BLUE = "#A5D8FF"
WHITE = "#F4F7FF"


class ExambroDXIntro(Scene):
    """A concise, animated logo reveal with synchronized original sound design."""

    def construct(self):
        if not LOGO.is_file():
            raise FileNotFoundError(f"ExambroDX launcher artwork not found: {LOGO}")
        if not SFX.is_file():
            raise FileNotFoundError(
                f"Intro SFX not found: {SFX}. Run scripts/generate_intro_sfx.py first."
            )

        self.camera.background_color = BG
        self.add_sound(str(SFX), time_offset=0)

        # Low-contrast technical grid keeps the frame composed without competing
        # with the product mark. The geometry is intentionally vector-based.
        grid = VGroup()
        for x in (-6, -4, -2, 0, 2, 4, 6):
            grid.add(Line(UP * 4 + RIGHT * x, DOWN * 4 + RIGHT * x))
        for y in (-3, -1.5, 0, 1.5, 3):
            grid.add(Line(LEFT * 7 + UP * y, RIGHT * 7 + UP * y))
        grid.set_stroke(color="#29405B", width=0.7, opacity=0.22)

        top_rule = Line(LEFT * 6.2 + UP * 3.25, RIGHT * 6.2 + UP * 3.25)
        top_rule.set_stroke(color="#315B85", width=1.2, opacity=0.65)

        # Keep the logo at a deliberate, readable size; do not scale it down
        # twice as the earlier draft did.
        logo = ImageMobject(str(LOGO)).set_height(1.95).move_to(UP * 0.72)
        outer_ring = Circle(radius=1.55, color="#315B85", stroke_width=2.2)
        inner_ring = Circle(radius=1.34, color="#24415F", stroke_width=1.0)
        outer_ring.move_to(logo.get_center())
        inner_ring.move_to(logo.get_center())

        orbit = VGroup(
            Dot(outer_ring.point_at_angle(PI / 2), radius=0.065, color=BLUE),
            Dot(outer_ring.point_at_angle(0), radius=0.045, color=PALE_BLUE),
            Dot(outer_ring.point_at_angle(3 * PI / 2), radius=0.05, color=BLUE),
        )

        title = Text(
            "EXAMBRODX",
            font="DejaVu Sans",
            weight="BOLD",
            font_size=52,
            color=WHITE,
        ).move_to(DOWN * 1.48)
        subtitle = Text(
            "Exams to be Safe",
            font="DejaVu Sans",
            font_size=24,
            color=BLUE,
        ).next_to(title, DOWN, buff=0.22)

        accent = Line(LEFT * 2.25, RIGHT * 2.25, color=BLUE, stroke_width=3.2)
        accent.next_to(subtitle, DOWN, buff=0.28)

        footer = Text(
            "ANDROID EXAM BROWSER",
            font="DejaVu Sans",
            font_size=13,
            color="#8FA8C2",
        ).next_to(accent, DOWN, buff=0.32)

        self.play(FadeIn(grid), FadeIn(top_rule), run_time=0.35)
        self.play(
            Create(outer_ring),
            Create(inner_ring),
            FadeIn(logo, scale=0.82),
            run_time=0.95,
            rate_func=smooth,
        )
        self.play(
            FadeIn(orbit, scale=0.55),
            Rotate(orbit, angle=1.05, about_point=outer_ring.get_center()),
            run_time=0.55,
            rate_func=smooth,
        )
        self.play(
            Write(title),
            run_time=0.78,
            rate_func=smooth,
        )
        self.play(
            AnimationGroup(
                FadeIn(subtitle, shift=UP * 0.18),
                Create(accent),
                lag_ratio=0.22,
            ),
            run_time=0.72,
            rate_func=smooth,
        )
        self.play(
            FadeIn(footer, shift=UP * 0.10),
            outer_ring.animate.set_stroke(opacity=0.72),
            inner_ring.animate.set_stroke(opacity=0.48),
            run_time=0.42,
        )
        self.play(
            logo.animate.shift(UP * 0.06),
            orbit.animate.set_opacity(0.55),
            run_time=0.28,
            rate_func=smooth,
        )
        self.play(
            logo.animate.shift(DOWN * 0.06),
            run_time=0.22,
            rate_func=smooth,
        )
        self.wait(1.25)
        self.play(
            FadeOut(
                VGroup(
                    grid, top_rule, logo, outer_ring, inner_ring, orbit,
                    title, subtitle, accent, footer,
                ),
                shift=UP * 0.10,
            ),
            run_time=0.62,
            rate_func=smooth,
        )

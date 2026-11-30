"""Trusted, bundled animation-plan API for ExambroDX.

This module deliberately exposes a small declarative API. It does not evaluate
Python supplied by a WebView, exam page, or user input.
"""

import json
import platform

API_VERSION = 1
PLAN_SCHEMA = "exambrodx.animation-plan.v1"
MAX_TITLE_LENGTH = 80


def runtime_info():
    """Return a JSON-compatible description of the embedded runtime."""
    return json.dumps(
        {
            "api_version": API_VERSION,
            "engine": "ExambroDX Python Animation Runtime",
            "python_version": platform.python_version(),
            "native_backend": "android-host",
            "manim_backend": "not-packaged",
        },
        separators=(",", ":"),
    )


def native_dependency_info():
    """Import and report the pinned scientific/image wheels in the APK."""
    import numpy
    from PIL import __version__ as pillow_version
    try:
        import scipy
    except ModuleNotFoundError as error:
        if error.name != "scipy":
            raise
        scipy_version = "not-installed"
    else:
        scipy_version = scipy.__version__

    return json.dumps(
        {
            "numpy": numpy.__version__,
            "scipy": scipy_version,
            "pillow": pillow_version,
        },
        separators=(",", ":"),
    )


def create_intro_plan(title):
    """Create a bounded declarative intro plan for the Android renderer."""
    if not isinstance(title, str):
        raise TypeError("title must be a string")

    normalized_title = title.strip()
    if not normalized_title:
        raise ValueError("title must not be empty")
    if len(normalized_title) > MAX_TITLE_LENGTH:
        raise ValueError("title exceeds the 80-character limit")

    return json.dumps(
        {
            "schema": PLAN_SCHEMA,
            "steps": [
                {"op": "show_text", "text": normalized_title, "duration_ms": 0},
                {"op": "fade_in", "duration_ms": 700},
                {"op": "wait", "duration_ms": 500},
                {"op": "scale", "factor": 1.12, "duration_ms": 400},
            ],
        },
        separators=(",", ":"),
    )

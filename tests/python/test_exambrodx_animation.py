import json
import unittest

import exambrodx_animation as animation


class AnimationRuntimeTests(unittest.TestCase):
    def test_runtime_info_reports_python_and_backend(self):
        info = json.loads(animation.runtime_info())
        self.assertEqual(info["api_version"], 1)
        self.assertEqual(info["native_backend"], "android-host")
        self.assertEqual(info["manim_backend"], "not-packaged")
        self.assertTrue(info["python_version"])

    def test_native_dependency_wheels_import(self):
        info = json.loads(animation.native_dependency_info())
        self.assertEqual(info["numpy"], "2.5.4")
        self.assertEqual(info["scipy"], "1.18.1")
        self.assertEqual(info["pillow"], "13.0.0")

    def test_intro_plan_is_declarative_and_bounded(self):
        plan = json.loads(animation.create_intro_plan("ExambroDX"))
        self.assertEqual(plan["schema"], "exambrodx.animation-plan.v1")
        self.assertEqual(
            [step["op"] for step in plan["steps"]],
            ["show_text", "fade_in", "wait", "scale"],
        )
        self.assertEqual(plan["steps"][0]["text"], "ExambroDX")

    def test_title_validation(self):
        with self.assertRaises(ValueError):
            animation.create_intro_plan("  ")
        with self.assertRaises(ValueError):
            animation.create_intro_plan("x" * 81)
        with self.assertRaises(TypeError):
            animation.create_intro_plan(123)


if __name__ == "__main__":
    unittest.main()

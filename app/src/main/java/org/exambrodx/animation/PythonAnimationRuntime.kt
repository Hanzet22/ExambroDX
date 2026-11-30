package org.exambrodx.animation

import android.content.Context
import com.chaquo.python.PyObject
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import org.json.JSONObject

data class PythonRuntimeInfo(
    val apiVersion: Int,
    val engine: String,
    val pythonVersion: String,
    val nativeBackend: String,
    val manimBackend: String,
    val numpyVersion: String,
    val scipyVersion: String,
    val pillowVersion: String
)

data class AnimationStep(
    val operation: String,
    val durationMs: Int,
    val text: String? = null,
    val factor: Double? = null
)

data class AnimationPlan(
    val schema: String,
    val steps: List<AnimationStep>
)

/**
 * Bridge to the trusted Python module bundled in the APK.
 *
 * This is not a sandbox and must never be used to execute Python received
 * from WebView content, exam pages, downloaded files, or arbitrary users.
 */
object PythonAnimationRuntime {
    private const val MODULE_NAME = "exambrodx_animation"
    private const val PLAN_SCHEMA = "exambrodx.animation-plan.v1"
    private const val MAX_TITLE_LENGTH = 80
    private const val MAX_STEPS = 16
    private const val MAX_TOTAL_DURATION_MS = 15_000
    private const val MIN_SCALE_FACTOR = 0.5
    private const val MAX_SCALE_FACTOR = 2.0

    @Synchronized
    fun initialize(context: Context): PythonRuntimeInfo {
        val module = module(context)
        val payload = JSONObject(module.callAttr("runtime_info").toString())
        val dependencies = JSONObject(
            module.callAttr("native_dependency_info").toString()
        )
        return PythonRuntimeInfo(
            apiVersion = payload.getInt("api_version"),
            engine = payload.getString("engine"),
            pythonVersion = payload.getString("python_version"),
            nativeBackend = payload.getString("native_backend"),
            manimBackend = payload.getString("manim_backend"),
            numpyVersion = dependencies.getString("numpy"),
            scipyVersion = dependencies.getString("scipy"),
            pillowVersion = dependencies.getString("pillow")
        )
    }

    @Synchronized
    fun createIntroPlan(context: Context, title: String): AnimationPlan {
        require(title.isNotBlank()) { "Title must not be empty" }
        require(title.length <= MAX_TITLE_LENGTH) {
            "Title exceeds the $MAX_TITLE_LENGTH-character limit"
        }

        val module = module(context)
        val payload = JSONObject(module.callAttr("create_intro_plan", title).toString())
        require(payload.getString("schema") == PLAN_SCHEMA) {
            "Unsupported animation plan schema"
        }

        val sourceSteps = payload.getJSONArray("steps")
        require(sourceSteps.length() in 1..MAX_STEPS) {
            "Animation plan must contain between 1 and $MAX_STEPS steps"
        }
        val steps = (0 until sourceSteps.length()).map { index ->
            val item = sourceSteps.getJSONObject(index)
            val operation = item.getString("op")
            require(operation in ALLOWED_OPERATIONS) {
                "Unsupported animation operation: $operation"
            }
            val duration = item.getInt("duration_ms")
            require(duration in 0..5_000) { "Animation duration is out of bounds" }
            val text = if (item.has("text")) item.getString("text") else null
            val factor = if (item.has("factor")) item.getDouble("factor") else null
            if (operation == "show_text") {
                require(!text.isNullOrBlank() && text.length <= MAX_TITLE_LENGTH) {
                    "Animation text is empty or exceeds the character limit"
                }
            }
            if (operation == "scale") {
                require(factor != null && factor.isFinite() &&
                    factor in MIN_SCALE_FACTOR..MAX_SCALE_FACTOR) {
                    "Animation scale factor is out of bounds"
                }
            }
            AnimationStep(operation, duration, text, factor)
        }
        require(steps.first().operation == "show_text") {
            "Animation plan must begin with show_text"
        }
        require(steps.count { it.operation == "show_text" } == 1) {
            "Animation plan must contain exactly one show_text step"
        }
        require(steps.sumOf { it.durationMs } <= MAX_TOTAL_DURATION_MS) {
            "Animation plan exceeds the total duration limit"
        }
        return AnimationPlan(PLAN_SCHEMA, steps)
    }

    private fun module(context: Context): PyObject {
        if (!Python.isStarted()) {
            Python.start(AndroidPlatform(context.applicationContext))
        }
        return Python.getInstance().getModule(MODULE_NAME)
    }

    private val ALLOWED_OPERATIONS = setOf("show_text", "fade_in", "wait", "scale")
}

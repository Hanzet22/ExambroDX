package org.exambrodx.animation

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PythonAnimationRuntimeInstrumentedTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun embeddedPythonAndNativeWheelsLoad() {
        val runtime = PythonAnimationRuntime.initialize(context)

        assertTrue(runtime.pythonVersion.startsWith("3.13."))
        assertEquals("2.3.2", runtime.numpyVersion)
        assertEquals("1.16.1", runtime.scipyVersion)
        assertEquals("13.0.0", runtime.pillowVersion)
    }

    @Test
    fun pythonPlanCrossesBridgeAndPassesValidation() {
        val plan = PythonAnimationRuntime.createIntroPlan(context, "ExambroDX")

        assertEquals("exambrodx.animation-plan.v1", plan.schema)
        assertEquals(
            listOf("show_text", "fade_in", "wait", "scale"),
            plan.steps.map { it.operation }
        )
        assertEquals("ExambroDX", plan.steps.first().text)
    }
}

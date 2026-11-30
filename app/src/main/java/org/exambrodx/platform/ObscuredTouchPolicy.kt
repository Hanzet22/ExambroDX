package org.exambrodx.platform

import android.view.MotionEvent
import android.view.View

/**
 * Detects Android's obscured-touch flags for a specific incoming touch event.
 *
 * This is deliberately event-scoped. It does not enumerate installed apps,
 * inspect other processes, identify overlay owners, or run background monitoring.
 */
object ObscuredTouchPolicy {
    fun isObscured(event: MotionEvent): Boolean {
        val flags = event.flags
        return flags and MotionEvent.FLAG_WINDOW_IS_OBSCURED != 0 ||
            flags and MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED != 0
    }

    /**
     * Enables Android's built-in filtering for fully obscured touches.
     * Use isObscured() in a view-specific touch handler when partial-obscuration
     * policy is also required. Do not replace an existing listener blindly.
     */
    fun enablePlatformFiltering(view: View) {
        view.filterTouchesWhenObscured = true
    }
}

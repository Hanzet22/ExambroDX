package org.exambrodx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceProfileTest {
    @Test
    fun allEightAppearanceProfilesAreAvailable() {
        assertEquals(8, AppearanceProfile.entries.size)
        assertEquals(
            setOf(
                "IPS Black",
                "AMOLED Black",
                "Super AMOLED Black",
                "Light",
                "High Contrast",
                "Black Normal",
                "Dynamic Color System",
                "Follow App Default"
            ),
            AppearanceProfile.entries.map { it.title }.toSet()
        )
    }

    @Test
    fun eachAppearanceProfileHasAnExplanation() {
        assertTrue(AppearanceProfile.entries.all { it.description.isNotBlank() })
    }

    @Test
    fun storedAppearanceProfileNamesRoundTrip() {
        AppearanceProfile.entries.forEach { profile ->
            assertEquals(profile, AppearanceProfile.valueOf(profile.name))
        }
    }
}

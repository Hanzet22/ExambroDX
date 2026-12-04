package org.exambrodx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeTypefaceProfileTest {

    @Test
    fun everyTypefaceOptionHasAStablePreviewIdentity() {
        assertEquals(8, NativeTypefaceProfile.entries.map { "typography-preview-${it.name.lowercase()}" }.toSet().size)
        assertTrue("Aa Bb 0123 · ExambroDX".isNotBlank())
    }

    @Test
    fun dynamicColorIsEnabledOnlyFromAndroid12() {
        assertEquals(false, supportsDynamicColor(29))
        assertEquals(false, supportsDynamicColor(30))
        assertEquals(true, supportsDynamicColor(31))
        assertEquals(true, supportsDynamicColor(36))
    }

    @Test
    fun systemDefaultAndSevenBundledFamiliesAreAvailable() {
        assertEquals(8, NativeTypefaceProfile.entries.size)
        assertEquals(NativeTypefaceProfile.SYSTEM_DEFAULT, NativeTypefaceProfile.entries.first())
        assertEquals(7, NativeTypefaceProfile.entries.count { it != NativeTypefaceProfile.SYSTEM_DEFAULT })
        assertEquals(8, NativeTypefaceProfile.entries.map { it.title }.toSet().size)
    }

    @Test
    fun storedTypefaceProfileNamesRoundTrip() {
        NativeTypefaceProfile.entries.forEach { profile ->
            assertEquals(profile, NativeTypefaceProfile.valueOf(profile.name))
            assertTrue(profile.title.isNotBlank())
        }
    }

    @Test
    fun typographyPreferenceIsLocalizedAcrossAllAppLocales() {
        assertEquals("Typography", AppLanguage.EN_US.text("settings.typography"))
        assertEquals("Typography", AppLanguage.EN_GB.text("settings.typography"))
        assertEquals("Tipografi", AppLanguage.ID_ID.text("settings.typography"))
        assertEquals("Tipografi", AppLanguage.MS_MY.text("settings.typography"))
        assertEquals("Bawaan sistem", AppLanguage.ID_ID.text("typography.system_default"))
        assertEquals("Lalai sistem", AppLanguage.MS_MY.text("typography.system_default"))
    }
}

package org.exambrodx

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {
    @Test
    fun restoresAllSupportedLocaleTags() {
        assertEquals(AppLanguage.EN_US, AppLanguage.fromTag("en-US"))
        assertEquals(AppLanguage.EN_GB, AppLanguage.fromTag("en-GB"))
        assertEquals(AppLanguage.ID_ID, AppLanguage.fromTag("id-ID"))
        assertEquals(AppLanguage.MS_MY, AppLanguage.fromTag("ms-MY"))
    }

    @Test
    fun acceptsLegacyStoredLanguageTags() {
        assertEquals(AppLanguage.EN_US, AppLanguage.fromTag("en"))
        assertEquals(AppLanguage.ID_ID, AppLanguage.fromTag("id"))
        assertEquals(AppLanguage.MS_MY, AppLanguage.fromTag("ms"))
    }

    @Test
    fun fallsBackToUsEnglishForUnknownTags() {
        assertEquals(AppLanguage.EN_US, AppLanguage.fromTag("xx-XX"))
        assertEquals(AppLanguage.EN_US, AppLanguage.fromTag(null))
    }

    @Test
    fun returnsLocaleSpecificHomeLabels() {
        assertEquals("Home", AppLanguage.EN_US.text("nav.home"))
        assertEquals("Beranda", AppLanguage.ID_ID.text("nav.home"))
        assertEquals("Laman Utama", AppLanguage.MS_MY.text("nav.home"))
    }
}

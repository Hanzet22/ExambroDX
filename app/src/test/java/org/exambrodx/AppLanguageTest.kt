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

    @Test
    fun localizesSessionAndCreateImportSurfacesAcrossAllLocales() {
        assertEquals("Sesi Ujian ExambroDX", AppLanguage.ID_ID.text("session.title"))
        assertEquals("Sesi Peperiksaan ExambroDX", AppLanguage.MS_MY.text("session.title"))
        assertEquals("Create / Import", AppLanguage.EN_GB.text("create.title"))
        assertEquals("Buat / Impor", AppLanguage.ID_ID.text("create.title"))
        assertEquals("Cipta / Import", AppLanguage.MS_MY.text("create.title"))
        assertEquals("Perihal ExambroDX", AppLanguage.MS_MY.text("about.title"))
    }
}

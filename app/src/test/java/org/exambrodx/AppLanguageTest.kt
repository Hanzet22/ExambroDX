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
    fun localizesAddressHelpAcrossAllLocales() {
        assertEquals("Enter an HTTPS examination address. Plain HTTP is blocked.", AppLanguage.EN_US.text("home.address_help"))
        assertEquals("Masukkan alamat ujian HTTPS. HTTP biasa diblokir.", AppLanguage.ID_ID.text("home.address_help"))
        assertEquals("Masukkan alamat peperiksaan HTTPS. HTTP biasa disekat.", AppLanguage.MS_MY.text("home.address_help"))
        for (locale in AppLanguage.entries) {
            assertEquals(false, locale.text("home.address_help").isBlank())
        }
    }

    @Test
    fun localizesExamTimeoutWarningsAcrossAllLocales() {
        assertEquals("Five minutes remaining. Finish and submit your work.", AppLanguage.EN_US.text("session.time_warning_5m"))
        assertEquals("Tersisa lima menit. Selesaikan dan kirim pekerjaanmu.", AppLanguage.ID_ID.text("session.time_warning_5m"))
        assertEquals("Baki lima minit. Selesaikan dan hantar kerja anda.", AppLanguage.MS_MY.text("session.time_warning_5m"))
        assertEquals("One minute remaining. The exam will submit itself when time ends.", AppLanguage.EN_GB.text("session.time_warning_1m"))
        assertEquals("Tersisa satu menit. Ujian akan terkirim otomatis saat waktu habis.", AppLanguage.ID_ID.text("session.time_warning_1m"))
        for (locale in AppLanguage.entries) {
            for (key in listOf("session.time_warning_5m", "session.time_warning_1m")) {
                assertEquals(false, locale.text(key).isBlank())
            }
        }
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
    @Test
    fun localizesNativeQuestionAndSecurityDialogsAcrossAllLocales() {
        assertEquals("Choose question type", AppLanguage.EN_US.text("native.choose_type"))
        assertEquals("Pilih jenis soal", AppLanguage.ID_ID.text("native.choose_type"))
        assertEquals("Pilih jenis soalan", AppLanguage.MS_MY.text("native.choose_type"))
        assertEquals("Tambahkan soal pilihan tunggal", AppLanguage.ID_ID.text("native.add_single"))
        assertEquals("Tambah soalan pilihan berganda", AppLanguage.MS_MY.text("native.add_multiple"))
        assertEquals("Hapus data situs web?", AppLanguage.ID_ID.text("native.clear_title"))
        assertEquals("Padam data laman web?", AppLanguage.MS_MY.text("native.clear_title"))
        assertEquals("Allowlist dan blocklist hanya diprovision oleh Proctor Version. Murid tidak dapat mengedit host.", AppLanguage.ID_ID.text("settings.hosts_provisioned"))
        assertEquals("Senarai dibenarkan dan disekat hanya diperuntukkan oleh Proctor Version. Pelajar tidak boleh menyunting hos.", AppLanguage.MS_MY.text("settings.hosts_provisioned"))
    }

    @Test
    fun localizesAppControlsAndBrowserAccessibilityDescriptionAcrossAllLocales() {
        assertEquals("App controls and diagnostics", AppLanguage.EN_US.text("settings.app_controls"))
        assertEquals("App controls and diagnostics", AppLanguage.EN_GB.text("settings.app_controls"))
        assertEquals("Kontrol aplikasi dan diagnostik", AppLanguage.ID_ID.text("settings.app_controls"))
        assertEquals("Kawalan aplikasi dan diagnostik", AppLanguage.MS_MY.text("settings.app_controls"))

        assertEquals("Request screen pinning", AppLanguage.EN_US.text("settings.request_screen_pinning"))
        assertEquals("Minta penyematan layar", AppLanguage.ID_ID.text("settings.request_screen_pinning"))
        assertEquals("Minta penyematan skrin", AppLanguage.MS_MY.text("settings.request_screen_pinning"))

        assertEquals("Examination website", AppLanguage.EN_US.text("browser.website_content_description"))
        assertEquals("Examination website", AppLanguage.EN_GB.text("browser.website_content_description"))
        assertEquals("Situs web ujian", AppLanguage.ID_ID.text("browser.website_content_description"))
        assertEquals("Laman peperiksaan", AppLanguage.MS_MY.text("browser.website_content_description"))
    }

    @Test
    fun localizesZeroStateResetAcrossAllLocales() {
        assertEquals("EDX Zero-State Reset (ZSR)", AppLanguage.EN_US.text("zsr.title"))
        assertEquals("EDX Zero-State Reset (ZSR)", AppLanguage.EN_GB.text("zsr.title"))
        assertEquals("EDX Zero-State Reset (ZSR)", AppLanguage.ID_ID.text("zsr.title"))
        assertEquals("EDX Zero-State Reset (ZSR)", AppLanguage.MS_MY.text("zsr.title"))

        assertEquals("Zero-state wipe (fresh install)", AppLanguage.EN_US.text("zsr.reset_data"))
        assertEquals("Hapus total (seperti install baru)", AppLanguage.ID_ID.text("zsr.reset_data"))
        assertEquals("Padam total (seperti pemasangan baru)", AppLanguage.MS_MY.text("zsr.reset_data"))

        assertEquals("Nyahpasang ExambroDX", AppLanguage.MS_MY.text("zsr.uninstall"))
        assertEquals("Hancurkan semuanya?", AppLanguage.ID_ID.text("zsr.confirm_title"))
        assertEquals("Musnahkan semuanya?", AppLanguage.MS_MY.text("zsr.confirm_title"))

        for (locale in AppLanguage.entries) {
            for (key in listOf("zsr.help", "zsr.confirm_text", "zsr.reset_started", "zsr.reset_failed", "zsr.uninstall_requested")) {
                assertEquals(false, locale.text(key).isBlank())
            }
        }
    }
}

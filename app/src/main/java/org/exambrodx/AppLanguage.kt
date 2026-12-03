package org.exambrodx

/** App-owned locale tags. Exam-authored content is never translated by this layer. */
internal enum class AppLanguage(val tag: String, val label: String) {
    EN_US("en-US", "English (United States)"),
    EN_GB("en-GB", "English (United Kingdom)"),
    ID_ID("id-ID", "Bahasa Indonesia"),
    MS_MY("ms-MY", "Bahasa Melayu (Malaysia)");

    val isIndonesian: Boolean get() = this == ID_ID
    val isMalay: Boolean get() = this == MS_MY

    fun text(key: String): String {
        val values = STRINGS[key] ?: return key
        return values[ordinal]
    }

    companion object {
        fun fromTag(value: String?): AppLanguage = entries.firstOrNull {
            it.tag.equals(value, ignoreCase = true)
        } ?: when (value?.lowercase()) {
            "id", "id-id" -> ID_ID
            "ms", "ms-my" -> MS_MY
            "en-gb" -> EN_GB
            else -> EN_US
        }

        private val STRINGS = mapOf(
            "nav.home" to listOf("Home", "Home", "Beranda", "Laman Utama"),
            "nav.settings" to listOf("Settings", "Settings", "Pengaturan", "Tetapan"),
            "nav.ua" to listOf("UA", "UA", "UA", "UA"),
            "nav.create_import" to listOf("Create / Import", "Create / Import", "Buat / Impor", "Cipta / Import"),
            "nav.about" to listOf("About", "About", "Tentang", "Perihal"),
            "nav.requirements" to listOf("Requirements", "Requirements", "Persyaratan", "Keperluan"),
            "home.welcome" to listOf("Welcome to ExambroDX", "Welcome to ExambroDX", "Selamat datang di ExambroDX", "Selamat datang ke ExambroDX"),
            "home.tagline" to listOf("No Paper, No Cheating", "No Paper, No Cheating", "Tanpa Kertas, Tanpa Kecurangan", "Tanpa Kertas, Tanpa Penipuan"),
            "home.history" to listOf("Last Session History", "Last Session History", "Riwayat Sesi Terakhir", "Sejarah Sesi Terakhir"),
            "home.no_history" to listOf("No previous exam session.", "No previous exam session.", "Belum ada sesi ujian sebelumnya.", "Tiada sesi peperiksaan terdahulu."),
            "home.exam_link" to listOf("HTTPS exam link", "HTTPS exam link", "Tautan ujian HTTPS", "Pautan peperiksaan HTTPS"),
            "home.file" to listOf("Input File", "Choose File", "Pilih Berkas", "Pilih Fail"),
            "home.link" to listOf("Input Link", "Open Link", "Buka Tautan", "Buka Pautan"),
            "home.scan_qr" to listOf("Scan QR", "Scan QR", "Pindai QR", "Imbas QR"),
            "home.device_requirements" to listOf("Device Requirements", "Device Requirements", "Persyaratan Perangkat", "Keperluan Peranti"),
            "home.checks_not_run" to listOf("Device checks have not run yet.", "Device checks have not run yet.", "Pemeriksaan perangkat belum dijalankan.", "Pemeriksaan peranti belum dijalankan."),
            "home.open_requirements" to listOf("Open Requirements", "Open Requirements", "Buka Persyaratan", "Buka Keperluan"),
            "browser.back" to listOf("Back", "Back", "Kembali", "Kembali"),
            "browser.forward" to listOf("Forward", "Forward", "Maju", "Seterusnya"),
            "browser.stop" to listOf("Stop", "Stop", "Hentikan", "Henti"),
            "browser.reload" to listOf("Reload", "Reload", "Muat Ulang", "Muat Semula"),
            "settings.title" to listOf("Settings", "Settings", "Pengaturan", "Tetapan"),
            "settings.local_only" to listOf("Local application controls. No ExambroDX account or cloud sync is used.", "Local application controls. No ExambroDX account or cloud sync is used.", "Kontrol aplikasi lokal. Tidak ada akun ExambroDX atau sinkronisasi cloud.", "Kawalan aplikasi setempat. Tiada akaun ExambroDX atau penyegerakan awan digunakan."),
            "settings.language" to listOf("Language", "Language", "Bahasa", "Bahasa"),
            "settings.appearance" to listOf("Appearance", "Appearance", "Tampilan", "Penampilan"),
            "settings.appearance_help" to listOf("Choose a visual profile. This setting is independent of language and accessibility support.", "Choose a visual profile. This setting is independent of language and accessibility support.", "Pilih profil tampilan. Pengaturan ini terpisah dari bahasa dan dukungan aksesibilitas.", "Pilih profil paparan. Tetapan ini berasingan daripada bahasa dan sokongan kebolehcapaian."),
            "settings.browser_security" to listOf("Browser security", "Browser security", "Keamanan browser", "Keselamatan pelayar"),
            "settings.allowed_hosts" to listOf("Manage allowed hosts", "Manage allowed hosts", "Kelola host yang diizinkan", "Urus hos yang dibenarkan"),
            "settings.website_data" to listOf("Website data", "Website data", "Data situs web", "Data laman web"),
            "settings.clear_data" to listOf("Clear website data", "Clear website data", "Hapus data situs web", "Padam data laman web"),
            "settings.diagnostics" to listOf("Diagnostics", "Diagnostics", "Diagnostik", "Diagnostik"),
            "settings.open_diagnostics" to listOf("Open Flutter diagnostics", "Open Flutter diagnostics", "Buka diagnostik Flutter", "Buka diagnostik Flutter"),
            "status.qr_opening" to listOf("Opening QR scanner...", "Opening QR scanner...", "Membuka pemindai QR...", "Membuka pengimbas QR..."),
            "status.qr_empty" to listOf("The QR code did not contain readable text.", "The QR code did not contain readable text.", "Kode QR tidak berisi teks yang dapat dibaca.", "Kod QR tidak mengandungi teks yang boleh dibaca."),
            "status.qr_cancelled" to listOf("QR scan cancelled.", "QR scan cancelled.", "Pemindaian QR dibatalkan.", "Imbasan QR dibatalkan."),
            "status.qr_unavailable" to listOf("QR scanner unavailable. Check Google Play services or enter the HTTPS link manually.", "QR scanner unavailable. Check Google Play services or enter the HTTPS link manually.", "Pemindai QR tidak tersedia. Periksa Google Play services atau masukkan tautan HTTPS secara manual.", "Pengimbas QR tidak tersedia. Semak Google Play services atau masukkan pautan HTTPS secara manual."),
            "status.invalid_https" to listOf("Invalid address. Use a valid HTTPS URL on the default port.", "Invalid address. Use a valid HTTPS URL on the default port.", "Alamat tidak valid. Gunakan URL HTTPS pada port standar.", "Alamat tidak sah. Gunakan URL HTTPS pada port lalai."),
            "status.opening_host" to listOf("Opening ", "Opening ", "Membuka ", "Membuka ")
        )
    }
}

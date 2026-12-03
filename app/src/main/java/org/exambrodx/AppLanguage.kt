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
            "intro.tagline" to listOf("Focused examination browser", "Focused examination browser", "Peramban ujian terfokus", "Pelayar peperiksaan berfokus"),
            "settings.security_help" to listOf("Manage exact HTTPS hostnames permitted for top-level exam navigation.", "Manage exact HTTPS hostnames permitted for top-level exam navigation.", "Kelola nama host HTTPS persis yang diizinkan untuk navigasi utama ujian.", "Urus nama hos HTTPS tepat yang dibenarkan untuk navigasi utama peperiksaan."),
            "settings.data_help" to listOf("Clear WebView cookies, cache, form data, site storage and history. This may sign you out.", "Clear WebView cookies, cache, form data, site storage and history. This may sign you out.", "Hapus kuki, cache, data formulir, penyimpanan situs, dan riwayat WebView. Tindakan ini mungkin mengeluarkan Anda dari situs.", "Padam kuki, cache, data borang, storan laman dan sejarah WebView. Tindakan ini mungkin menyebabkan anda dilog keluar."),
            "settings.diagnostics_help" to listOf("Open the separate Flutter diagnostics surface.", "Open the separate Flutter diagnostics surface.", "Buka antarmuka diagnostik Flutter yang terpisah.", "Buka paparan diagnostik Flutter yang berasingan."),
            "ua.title" to listOf("User Agent", "User Agent", "User-Agent", "User-Agent"),
            "ua.description" to listOf("The User-Agent string is sent to websites and can affect how they present their pages.", "The User-Agent string is sent to websites and can affect how they present their pages.", "String User-Agent dikirim ke situs web dan dapat memengaruhi cara situs menampilkan halaman.", "Rentetan User-Agent dihantar ke laman web dan boleh mempengaruhi cara laman memaparkan halaman."),
            "ua.system_default" to listOf("System default", "System default", "Default sistem", "Lalai sistem"),
            "ua.system_help" to listOf("Use the Android System WebView default string.", "Use the Android System WebView default string.", "Gunakan string bawaan Android System WebView.", "Gunakan rentetan lalai Android System WebView."),
            "ua.templates" to listOf("10 User-Agent templates", "10 User-Agent templates", "10 templat User-Agent", "10 templat User-Agent"),
            "ua.webview_default" to listOf("Android System WebView default", "Android System WebView default", "Default Android System WebView", "Lalai Android System WebView"),
            "ua.custom" to listOf("Custom User-Agent", "Custom User-Agent", "User-Agent khusus", "User-Agent tersuai"),
            "ua.string" to listOf("User-Agent string", "User-Agent string", "String User-Agent", "Rentetan User-Agent"),
            "ua.paste" to listOf("Paste a custom User-Agent string", "Paste a custom User-Agent string", "Tempel string User-Agent khusus", "Tampal rentetan User-Agent tersuai"),
            "ua.apply" to listOf("Apply User-Agent", "Apply User-Agent", "Terapkan User-Agent", "Gunakan User-Agent"),
            "ua.future" to listOf("Changes apply to future page loads. A reload may be needed.", "Changes apply to future page loads. A reload may be needed.", "Perubahan berlaku pada pemuatan halaman berikutnya. Halaman mungkin perlu dimuat ulang.", "Perubahan berkuat kuasa pada pemuatan halaman seterusnya. Halaman mungkin perlu dimuat semula."),
            "create.title" to listOf("Create / Import", "Create / Import", "Buat / Impor", "Cipta / Import"),
            "create.description" to listOf("Create or import encrypted ExambroDX .edx examination packages. Package contents use AES-256-GCM.", "Create or import encrypted ExambroDX .edx examination packages. Package contents use AES-256-GCM.", "Buat atau impor paket ujian ExambroDX .edx terenkripsi. Isi paket menggunakan AES-256-GCM.", "Cipta atau import pakej peperiksaan ExambroDX .edx yang disulitkan. Kandungan pakej menggunakan AES-256-GCM."),
            "create.import_title" to listOf("Import examination file", "Import examination file", "Impor berkas ujian", "Import fail peperiksaan"),
            "create.import_help" to listOf("Import an .edx package using Android's document picker. The package password is verified locally; no account or cloud service is used.", "Import an .edx package using Android's document picker. The package password is verified locally; no account or cloud service is used.", "Impor paket .edx melalui pemilih dokumen Android. Kata sandi paket diverifikasi secara lokal; akun dan layanan cloud tidak digunakan.", "Import pakej .edx menggunakan pemilih dokumen Android. Kata laluan pakej disahkan secara setempat; tiada akaun atau perkhidmatan awan digunakan."),
            "create.selected" to listOf("Selected: {value}", "Selected: {value}", "Dipilih: {value}", "Dipilih: {value}"),
            "create.unlocked" to listOf("Unlocked exam: {value}", "Unlocked exam: {value}", "Ujian terbuka: {value}", "Peperiksaan dibuka: {value}"),
            "create.count" to listOf("Question count: {value}", "Question count: {value}", "Jumlah soal: {value}", "Bilangan soalan: {value}"),
            "create.import_button" to listOf("Import .edx package", "Import .edx package", "Impor paket .edx", "Import pakej .edx"),
            "create.package" to listOf("Create encrypted .edx package", "Create encrypted .edx package", "Buat paket .edx terenkripsi", "Cipta pakej .edx yang disulitkan"),
            "create.start" to listOf("Start exam session", "Start exam session", "Mulai sesi ujian", "Mulakan sesi peperiksaan"),
            "create.shortcut_title" to listOf("Create local exam shortcut", "Create local exam shortcut", "Buat pintasan ujian lokal", "Cipta pintasan peperiksaan setempat"),
            "create.shortcut_help" to listOf("Enter an HTTPS exam address on Home first.", "Enter an HTTPS exam address on Home first.", "Masukkan alamat ujian HTTPS di Beranda terlebih dahulu.", "Masukkan alamat peperiksaan HTTPS pada Laman Utama terlebih dahulu."),
            "create.shortcut_save" to listOf("Save current address locally", "Save current address locally", "Simpan alamat saat ini secara lokal", "Simpan alamat semasa secara setempat"),
            "create.package_note" to listOf("Exam questions are stored in the encrypted package and rendered locally. Answers remain in the active session memory; this standalone build does not upload results or calculate scores without an answer key.", "Exam questions are stored in the encrypted package and rendered locally. Answers remain in the active session memory; this standalone build does not upload results or calculate scores without an answer key.", "Soal ujian disimpan dalam paket terenkripsi dan ditampilkan secara lokal. Jawaban tersimpan di memori sesi aktif; versi mandiri ini tidak mengunggah hasil atau menghitung nilai tanpa kunci jawaban.", "Soalan peperiksaan disimpan dalam pakej yang disulitkan dan dipaparkan secara setempat. Jawapan kekal dalam memori sesi aktif; binaan kendiri ini tidak memuat naik keputusan atau mengira markah tanpa skema jawapan."),
            "requirements.title" to listOf("Device Requirements", "Device Requirements", "Persyaratan Perangkat", "Keperluan Peranti"),
            "requirements.intro" to listOf("Native device checks are not connected yet. No requirement will be marked passed until checks are available.", "Native device checks are not connected yet. No requirement will be marked passed until checks are available.", "Pemeriksaan perangkat bawaan belum tersedia. Tidak ada persyaratan yang akan ditandai lulus sebelum pemeriksaan tersedia.", "Pemeriksaan peranti asli belum tersedia. Tiada keperluan akan ditandakan lulus sehingga pemeriksaan tersedia."),
            "requirements.not_checked" to listOf("Not checked", "Not checked", "Belum diperiksa", "Belum diperiksa"),
            "requirements.dnd" to listOf("Notification interruption status", "Notification interruption status", "Status gangguan notifikasi", "Status gangguan pemberitahuan"),
            "requirements.keyboard" to listOf("Default IME and physical input devices", "Default IME and physical input devices", "IME bawaan dan perangkat input fisik", "IME lalai dan peranti input fizikal"),
            "requirements.bluetooth" to listOf("Bluetooth adapter state", "Bluetooth adapter state", "Status adaptor Bluetooth", "Status penyesuai Bluetooth"),
            "requirements.sound" to listOf("Ringer and vibration state", "Ringer and vibration state", "Status dering dan getaran", "Status dering dan getaran"),
            "requirements.integrity" to listOf("Installer source and signing certificate", "Installer source and signing certificate", "Sumber penginstal dan sertifikat penandatangan", "Sumber pemasang dan sijil tandatangan"),
            "requirements.environment" to listOf("Clone, virtual and root indicators", "Clone, virtual and root indicators", "Indikator aplikasi kloning, virtual, dan root", "Petunjuk aplikasi klon, maya dan root"),
            "requirements.hardware" to listOf("Physical device or emulator indicators", "Physical device or emulator indicators", "Indikator perangkat fisik atau emulator", "Petunjuk peranti fizikal atau emulator"),
            "about.title" to listOf("About ExambroDX", "About ExambroDX", "Tentang ExambroDX", "Perihal ExambroDX"),
            "about.subtitle" to listOf("Standalone Android examination browser", "Standalone Android examination browser", "Peramban ujian Android mandiri", "Pelayar peperiksaan Android kendiri"),
            "about.application" to listOf("Application", "Application", "Aplikasi", "Aplikasi"),
            "about.version" to listOf("Version 0.1.0", "Version 0.1.0", "Versi 0.1.0", "Versi 0.1.0"),
            "about.minimum" to listOf("Minimum Android: 10 (API 29)", "Minimum Android: 10 (API 29)", "Android minimum: 10 (API 29)", "Android minimum: 10 (API 29)"),
            "about.architecture" to listOf("Target architecture: arm64-v8a", "Target architecture: arm64-v8a", "Arsitektur target: arm64-v8a", "Seni bina sasaran: arm64-v8a"),
            "about.no_backend" to listOf("No ExambroDX backend, account, authentication or cloud service.", "No ExambroDX backend, account, authentication or cloud service.", "Tidak ada backend, akun, autentikasi, atau layanan cloud ExambroDX.", "Tiada bahagian belakang, akaun, pengesahan atau perkhidmatan awan ExambroDX."),
            "about.browser_system" to listOf("Browser and system", "Browser and system", "Peramban dan sistem", "Pelayar dan sistem"),
            "about.webview" to listOf("Exam pages are rendered by Android System WebView supplied and updated separately by the device provider.", "Exam pages are rendered by Android System WebView supplied and updated separately by the device provider.", "Halaman ujian ditampilkan oleh Android System WebView yang disediakan dan diperbarui secara terpisah oleh penyedia perangkat.", "Halaman peperiksaan dipaparkan oleh Android System WebView yang dibekalkan dan dikemas kini secara berasingan oleh pembekal peranti."),
            "about.native_ui" to listOf("Kotlin / Java and Jetpack Compose provide the native application interface.", "Kotlin / Java and Jetpack Compose provide the native application interface.", "Kotlin / Java dan Jetpack Compose menyediakan antarmuka aplikasi native.", "Kotlin / Java dan Jetpack Compose menyediakan antara muka aplikasi asli."),
            "about.flutter" to listOf("The optional tools build flavor uses Flutter for the separate diagnostics surface; the standard browser build does not bundle Flutter.", "The optional tools build flavor uses Flutter for the separate diagnostics surface; the standard browser build does not bundle Flutter.", "Varian build alat opsional menggunakan Flutter untuk antarmuka diagnostik terpisah; build peramban standar tidak menyertakan Flutter.", "Varian binaan alat pilihan menggunakan Flutter untuk paparan diagnostik berasingan; binaan pelayar standard tidak menyertakan Flutter."),
            "about.package_crypto" to listOf("Native .edx packages use AES-256-GCM with password-based key derivation. See the format documentation for v1 details and current package limitations.", "Native .edx packages use AES-256-GCM with password-based key derivation. See the format documentation for v1 details and current package limitations.", "Paket .edx native menggunakan AES-256-GCM dengan derivasi kunci berbasis kata sandi. Lihat dokumentasi format untuk detail v1 dan batasan paket saat ini.", "Pakej .edx asli menggunakan AES-256-GCM dengan terbitan kunci berasaskan kata laluan. Rujuk dokumentasi format untuk butiran v1 dan had pakej semasa."),
            "about.license" to listOf("License and warranty", "Licence and warranty", "Lisensi dan garansi", "Lesen dan waranti"),
            "about.license_text" to listOf("ExambroDX core source code: GNU Affero General Public License v3.0 only (AGPL-3.0-only).", "ExambroDX core source code: GNU Affero General Public License v3.0 only (AGPL-3.0-only).", "Kode sumber inti ExambroDX: GNU Affero General Public License v3.0 saja (AGPL-3.0-only).", "Kod sumber teras ExambroDX: GNU Affero General Public License v3.0 sahaja (AGPL-3.0-only)."),
            "about.warranty" to listOf("The software is provided without warranty as described by the license. Third-party components retain their own licenses.", "The software is provided without warranty as described by the licence. Third-party components retain their own licences.", "Perangkat lunak disediakan tanpa garansi sebagaimana dijelaskan dalam lisensi. Komponen pihak ketiga tetap mengikuti lisensinya masing-masing.", "Perisian disediakan tanpa waranti seperti yang diterangkan dalam lesen. Komponen pihak ketiga kekal tertakluk pada lesen masing-masing."),
            "about.notices" to listOf("See the repository LICENSE and third-party notices for full legal terms and attributions.", "See the repository LICENCE and third-party notices for full legal terms and attributions.", "Lihat LICENSE repositori dan pemberitahuan pihak ketiga untuk ketentuan hukum serta atribusi lengkap.", "Rujuk LICENCE repositori dan notis pihak ketiga untuk terma undang-undang serta atribusi penuh."),
            "about.privacy" to listOf("Privacy and security", "Privacy and security", "Privasi dan keamanan", "Privasi dan keselamatan"),
            "about.telemetry" to listOf("No hidden telemetry or collection of exam credentials. Navigation policy and website data controls are handled locally.", "No hidden telemetry or collection of exam credentials. Navigation policy and website data controls are handled locally.", "Tidak ada telemetri tersembunyi atau pengumpulan kredensial ujian. Kebijakan navigasi dan kontrol data situs ditangani secara lokal.", "Tiada telemetri tersembunyi atau pengumpulan kelayakan peperiksaan. Dasar navigasi dan kawalan data laman diuruskan secara setempat."),
            "about.security_disclaimer" to listOf("Security restrictions are not a guarantee that a personal device is tamper-proof or that every external exam website is safe.", "Security restrictions are not a guarantee that a personal device is tamper-proof or that every external exam website is safe.", "Pembatasan keamanan bukan jaminan bahwa perangkat pribadi tidak dapat dimanipulasi atau setiap situs ujian eksternal aman.", "Sekatan keselamatan bukan jaminan bahawa peranti peribadi tidak boleh diusik atau setiap laman peperiksaan luaran selamat."),
            "session.title" to listOf("ExambroDX Exam Session", "ExambroDX Exam Session", "Sesi Ujian ExambroDX", "Sesi Peperiksaan ExambroDX"),
            "session.time_expired" to listOf("Time expired · session submitted", "Time expired · session submitted", "Waktu habis · sesi dikirim", "Masa tamat · sesi dihantar"),
            "session.submitted" to listOf("Session submitted", "Session submitted", "Sesi dikirim", "Sesi dihantar"),
            "session.in_progress" to listOf("In progress · {answered} / {total} answered", "In progress · {answered} / {total} answered", "Berlangsung · {answered} / {total} terjawab", "Sedang berlangsung · {answered} / {total} dijawab"),
            "session.time_remaining" to listOf("Time remaining: {value}", "Time remaining: {value}", "Sisa waktu: {value}", "Baki masa: {value}"),
            "session.question" to listOf("Question {number} · {points} point(s)", "Question {number} · {points} point(s)", "Soal {number} · {points} poin", "Soalan {number} · {points} mata"),
            "session.your_answer" to listOf("Your answer", "Your answer", "Jawaban Anda", "Jawapan anda"),
            "session.recorded" to listOf("Submission recorded locally", "Submission recorded locally", "Pengiriman tersimpan secara lokal", "Penyerahan direkodkan secara setempat"),
            "session.answer_count" to listOf("{answered} of {total} questions have an answer.", "{answered} of {total} questions have an answer.", "{answered} dari {total} soal telah dijawab.", "{answered} daripada {total} soalan telah dijawab."),
            "session.no_key" to listOf("This package does not contain an answer key, so ExambroDX does not calculate a score.", "This package does not contain an answer key, so ExambroDX does not calculate a score.", "Paket ini tidak berisi kunci jawaban, sehingga ExambroDX tidak menghitung nilai.", "Pakej ini tidak mengandungi skema jawapan, jadi ExambroDX tidak mengira markah."),
            "session.close" to listOf("Close session", "Close session", "Tutup sesi", "Tutup sesi"),
            "session.submit" to listOf("Submit exam", "Submit exam", "Kirim ujian", "Hantar peperiksaan"),
            "session.required" to listOf("Answer required questions ({value} left)", "Answer required questions ({value} left)", "Jawab soal wajib ({value} tersisa)", "Jawab soalan wajib ({value} lagi)"),
            "session.exit" to listOf("Exit session", "Exit session", "Keluar dari sesi", "Keluar sesi"),
            "session.confirm_title" to listOf("Submit examination?", "Submit examination?", "Kirim ujian?", "Hantar peperiksaan?"),
            "session.confirm_text" to listOf("After submission, answers in this session become read-only.", "After submission, answers in this session become read-only.", "Setelah dikirim, jawaban dalam sesi ini tidak dapat diubah.", "Selepas dihantar, jawapan dalam sesi ini tidak boleh diubah."),
            "session.continue" to listOf("Continue exam", "Continue exam", "Lanjutkan ujian", "Teruskan peperiksaan"),
            "session.submit_short" to listOf("Submit", "Submit", "Kirim", "Hantar"),
            "activity.package_missing" to listOf("Exam package data is missing.", "Exam package data is missing.", "Data paket ujian tidak ditemukan.", "Data pakej peperiksaan tiada."),
            "activity.package_open_error" to listOf("Unable to open this exam package.", "Unable to open this exam package.", "Tidak dapat membuka paket ujian ini.", "Tidak dapat membuka pakej peperiksaan ini."),
        )
    }
}

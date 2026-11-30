# ExambroDX Research Update — 2026-11-30

This update consolidates a second research pass across Android platform documentation, public GitHub repositories, web search, and scholarly literature. It translates evidence into implementation decisions. CI/CD is a supporting validation mechanism only; it is not a development stop condition.

## 1. Android WebView security findings

Official Android guidance reinforces these requirements:

- Parse navigation targets as URIs and validate both scheme and complete hostname. Do not use substring checks such as `contains()` or naïve `startsWith()` checks for domain trust.
- Keep WebView JavaScript interfaces disabled for external exam pages. A JavaScript bridge is exposed across frames and can turn untrusted page content into native-app access.
- Keep Safe Browsing enabled and return to safety on threat callbacks.
- Disable local file and content access unless a documented feature requires them. Do not enable universal file-URL access. Prefer `WebViewAssetLoader` for future app-owned local content.
- Disable mixed content and cleartext network traffic. Cancel TLS certificate errors; never offer a bypass.
- Handle external navigation, uploads, downloads, and device permissions through explicit native policy.
- Use a local exact-host allowlist for legitimate login/CDN redirects. Never substitute wildcard or substring matching for explicit trust.

Official references:
- https://developer.android.com/privacy-and-security/security-best-practices
- https://developer.android.com/privacy-and-security/risks/unsafe-uri-loading
- https://developer.android.com/privacy-and-security/risks/insecure-webview-native-bridges
- https://developer.android.com/privacy-and-security/risks/webview-unsafe-file-inclusion
- https://developer.android.com/develop/ui/views/layout/webapps/managing-webview
- https://developer.android.com/work/dpc/dedicated-devices/lock-task-mode

## 2. Kiosk and focus-mode boundary

Screen pinning is user-controlled and is not equivalent to managed Lock Task Mode. Full managed kiosk behavior requires a device policy controller (DPC) to allowlist the application. ExambroDX must describe the active mode accurately and retain a documented recovery/exit path. Fullscreen, immersive flags, and screenshot protection are presentation/device controls, not proof against all forms of cheating or capture.

## 3. Accessibility evidence

The Undermind literature review completed on 2026-11-30 and returned 256 relevant papers. Its summary emphasizes that accessibility is an end-to-end property across the native Android shell and the external WebView page. Automated scans and standards conformance alone do not establish that a real exam flow is usable.

Proposed acceptance gates:
- Every native action exposes an accurate accessible name, role, and state; focus order is logical.
- Start-to-submit flows are tested with TalkBack, external keyboard/D-pad, and Switch Access.
- System font scaling and magnification do not clip controls or hide content.
- Do not convey a critical state using color, sound, or animation alone.
- Audiovisual instructions need captions or equivalent text.
- Avoid flashing and non-essential motion; provide predictable layouts and clear error recovery.
- Announce remaining time and warnings accessibly. Any extra time or accommodation must come from the exam organizer/site; ExambroDX must not silently alter examination timing.
- Use at least 48 dp targets for native interactive controls as the Android/Material design target.
- Test the external exam site separately: ExambroDX cannot repair inaccessible HTML or scripts served by a third party.

Relevant scholarly sources:
- Alshayban, Ahmed & Malek (2020), “Accessibility Issues in Android Apps: State of Affairs, Sentiments, and Ways Forward,” DOI: https://doi.org/10.1145/3377811.3380392
- Andrade et al. (2024), “Investigating the accessibility of popular mobile Android apps: a prevalence, category, and language study,” DOI: https://doi.org/10.5753/webmedia.2024.242041
- Alotaibi, Chiou & Halfond (2022), “Automated Detection of TalkBack Interactive Accessibility Failures in Android Applications,” DOI: https://doi.org/10.1109/ICST53961.2022.00033
- di Gregorio et al. (2022), “The making of accessible Android applications: an empirical study on the state of the practice,” DOI: https://doi.org/10.1007/s10664-022-10182-x
- Rodriguez-Ascaso et al. (2024), “Performance of students with different accessibility needs and preferences in ‘Design for All’ MOOCs,” DOI: https://doi.org/10.1371/journal.pone.0299090
- Almeida et al. (2020), “Development of an online digital resource accessible for students with visual impairment or blindness: Challenges and strategies,” DOI: https://doi.org/10.3233/WOR-203085
- Chemnad & Othman (2024), “Digital accessibility in the era of artificial intelligence—Bibliometric analysis and systematic review,” DOI: https://doi.org/10.3389/frai.2024.1349668

The MOOC study involved 765 learners and reported associations between screen-reader/caption use and performance in its particular course context. These are associations, not proof that assistive technology itself causes better outcomes; the study should inform inclusive design, not be used to infer an individual student's ability.

A small mobile-health accessibility study also reported barriers for users with visual and dexterity impairments (DOI: https://doi.org/10.3390/ijerph18073669). It is adjacent evidence about mobile interaction barriers, not direct evidence about examination software.

## 4. GitHub reference review

Public GitHub search again surfaced existing Android exam-browser examples and kiosk projects. They remain reference material only. Repository visibility does not grant permission to reuse code. Before adapting any implementation, inspect the exact LICENSE file, dependency licenses, notices, and maintenance state. ExambroDX implementation is being written independently against official Android APIs.

## 5. Current implementation decisions

- Kotlin owns the native activity, UI, and browser lifecycle.
- Java `WebViewSettingsAdapter` centralizes the security-sensitive WebView configuration.
- Android System WebView is the renderer; the surrounding application remains native.
- HTTPS is required on the default port. A local exact-host allowlist supports explicitly trusted authentication/CDN hosts; wildcard matching is rejected.
- JavaScript is enabled only because external exam sites commonly require it; no JavaScript-to-native bridge is exposed.
- Local file/content access and mixed content are disabled. Safe Browsing is enabled. TLS errors are cancelled.
- Rust, C++, and Go remain separate native modules and will be integrated only behind narrow interfaces with a concrete requirement. Their presence in the architecture does not justify unnecessary duplicate code or a local server.

## 6. Validation status and known limitations

The Android source now includes a native browser screen, a Java WebView settings adapter, URL/host policy logic, and unit tests. It has not yet been built or run on a physical device in this research pass. No claim of APK readiness, runtime correctness, or accessibility conformance is made.

The exact-host allowlist is local and explicit. It currently governs top-level navigation; subresource requests are handled by WebView and the remote exam page. This is not a complete browser sandbox or an anti-cheat guarantee.

CI/CD can catch build and regression issues, but implementation and manual device validation continue independently of pipeline status.


## CI failure diagnosis

The first Android CI run failed before Gradle was installed or any tests ran. The Android SDK setup action attempted to install the removed legacy SDK package \`tools\`, producing \`Failed to find package 'tools'\`. The workflow now requests only \`platform-tools\` from the setup action and explicitly installs \`platforms;android-36\` and \`build-tools;36.0.0\` with \`sdkmanager\`. This is an environment setup failure, not an application source failure.

## File chooser and local website-data controls

The native WebView host now mediates page-requested file selection through Android's system document picker. Only user-selected \`content://\` URIs are returned to the WebView callback. No broad storage permission is added, and camera capture is not implicitly granted.

A confirmation-gated **Clear website data** action removes WebView cookies, cache, history, form data, SSL preferences, and Web Storage. It retains ExambroDX's locally stored exact-host allowlist. Users are warned this may sign them out of external exam sites.

## Evidence and implementation implications

- Android's WebView security guidance recommends disabling local file access for untrusted web content. ExambroDX keeps file/content access disabled and uses the Android document picker for explicit user selection.
- Android security guidance warns against privileged JavaScript interfaces for untrusted pages and recommends HTTPS plus scheme/host validation. ExambroDX exposes no JavaScript-to-native bridge.
- An empirical MOOC study involving 765 learners reported associations between screen-reader/caption use and assessment performance in its specific course setting. This is not causal evidence and is not a direct test of exam-browser software; it supports testing assistive-technology compatibility rather than assuming it.
- A 2024 systematic review of digital accessibility research found uneven attention across disability groups. ExambroDX should validate TalkBack, captions where media is rendered, keyboard/focus behavior, text scaling, and clear error/status announcements rather than treating a single automated score as sufficient.

## Additional sources

- Android WebView unsafe file inclusion: https://developer.android.com/privacy-and-security/risks/webview-unsafe-file-inclusion
- Android WebView native bridges: https://developer.android.com/privacy-and-security/risks/insecure-webview-native-bridges
- Android WebView management and Safe Browsing: https://developer.android.com/develop/ui/views/layout/webapps/managing-webview
- Android document picker: https://developer.android.com/training/data-storage/shared/documents-files
- Android SDK setup action: https://github.com/android-actions/setup-android
- Rodriguez-Ascaso et al. (2024): https://doi.org/10.1371/journal.pone.0299090
- Chemnad & Othman (2024): https://doi.org/10.3389/frai.2024.1349668
- Almeida et al. (2020): https://doi.org/10.3233/WOR-203085

These papers do not validate ExambroDX itself; their methods and populations constrain how their findings should be applied.

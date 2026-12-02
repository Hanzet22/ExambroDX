# ExambroDX — Accessibility and WebView Security Baseline

**Status:** Engineering baseline  
**Applies to:** Android 12+ (API 31), `arm64-v8a`, native Kotlin/Java UI with Android System WebView  
**Scope:** ExambroDX application shell and its handling of external examination websites

This document converts current Android, W3C, and scholarly guidance into implementation and test requirements. It does not certify third-party exam websites as accessible.

## 1. Accessibility model

Accessibility has two independently testable surfaces:

1. **Native shell:** launch, URL entry, browser controls, dialogs, settings, loading/error states, focus mode, and exit/recovery.
2. **External exam content:** pages rendered by Android System WebView. Their semantics, keyboard support, contrast, and assessment accommodations are primarily controlled by the exam-site operator.

ExambroDX must not claim that an accessible native shell makes every loaded examination page accessible. Show a concise notice when a page's accessibility cannot be verified, and provide a clear, documented way to exit or recover.

## 2. Native UI requirements

The current native shell provides system light/dark resource variants, contrast-aware system-bar icons, edge-to-edge inset handling (including the on-screen keyboard and display cutouts), native fullscreen presentation, and WebView page-requested custom fullscreen views. Android Back exits a custom view and the prior system-bar state is restored. Orientation and window-size changes are handled without recreating the active WebView session. Status messages retain their visible text for TalkBack, while the visual progress bar updates without announcing every percentage point. Fullscreen retains transient system-bar recovery; screen pinning is a separate user-confirmed Android feature with an explicit explanation of its limitations.

### Visual access
- Use scalable Android text units (`sp`) and honor system font/display scaling.
- Do not clip, overlap, or hide essential controls at enlarged text sizes.
- Target WCAG 2.2 AA contrast: at least 4.5:1 for ordinary text and 3:1 for large text. The current primary/muted text palette exceeds 9:1 against its matching light/dark surface colors.
- Never communicate status or errors through color alone; pair color with text, icon semantics, or shape.
- Keep essential controls visible in light and dark themes and at narrow viewport widths.
- Provide descriptive labels for icons and controls; mark decorative graphics as decorative.

### Screen-reader and focus access
- Every interactive control must expose a meaningful accessible name, role, state, and action.
- Keep TalkBack traversal order aligned with visual and task order.
- Announce loading completion, connection errors, and important state changes without repeatedly interrupting the user.
- Avoid gesture-only actions. Every essential operation must have a discoverable accessible action or a standard control.
- Do not create keyboard or accessibility focus traps. Focus must move between native controls and WebView content and back again.
- Preserve visible keyboard focus and support external keyboard/D-pad navigation where the underlying page supports it.

### Motor and interaction access
- Native touch targets should be at least 48 × 48 dp, following Android guidance.
- Avoid requiring precise swipes, long-presses, or simultaneous gestures for essential operations.
- Ensure browser controls remain reachable with Switch Access and alternative input devices.

### Hearing and cognitive access
- Important state changes must have a visual/textual equivalent; audio must never be the only signal.
- Use plain, concise error messages that explain what happened and the next safe action.
- Keep navigation and settings predictable; do not add unnecessary animations, countdown effects, or decorative motion.
- Respect system animation/reduced-motion preferences where applicable.

## 3. WebView accessibility requirements

- Do not disable user zoom or text scaling as a blanket compatibility shortcut.
- Test text resizing, reflow, orientation changes, and narrow screen layouts on actual supported WebView providers.
- Do not override WebView text scaling without testing system font scale and page behavior together.
- Preserve platform accessibility services and WebView accessibility semantics; do not hide the WebView from accessibility services.
- Test the external exam page itself. If its content has inaccessible controls, missing labels, keyboard traps, or inaccessible time limits, ExambroDX cannot repair that reliably from the browser shell.
- Do not inject scripts to rewrite exam content, inspect answers, or silently alter the assessment workflow.

WCAG 2.2 is the normative web-content reference. W3C's WCAG2Mobile document is informative draft guidance for applying WCAG to native and hybrid mobile apps; it is not itself a normative conformance standard.

## 4. Accessibility test matrix

| Area | Required test | Pass condition |
|---|---|---|
| TalkBack | Navigate every native screen linearly and by touch exploration | Controls have useful labels; order is logical; primary flows complete |
| Switch Access | Use auto-scan and switch selection | All essential native actions are reachable without gesture-only interaction |
| Keyboard/D-pad | Navigate URL entry, controls, dialogs, and WebView | Focus is visible, ordered, and can leave every component |
| Text scaling | Increase system font size and display size; test large text in WebView | No clipped essential controls or lost functionality |
| Contrast | Check normal text, large text, icons, borders, and focus indicators | Meets applicable contrast targets |
| Color independence | Inspect errors, loading, allowed/blocked navigation, and focus states without relying on hue | Status remains understandable |
| Motion | Enable system animation reduction where available | No essential information depends on motion |
| Layout | Test portrait/landscape and narrow display widths | Content and controls remain usable |
| Network failure | Offline launch, DNS/network failure, TLS error, WebView provider unavailable | Clear, accessible recovery state; no silent failure |
| Web content | Test representative exam pages with TalkBack and keyboard | Page-level issues are documented; app does not claim unsupported conformance |
| Low-resource device | Test on minimum supported API and a low-memory ARM64 device | No avoidable crash or blocking UI; progress/error feedback is timely |

Automated scanners are useful, but they do not replace manual assistive-technology testing.

## 5. WebView security baseline

### Navigation and transport
- Accept only explicitly supported schemes; the default in-WebView scheme is HTTPS.
- Parse and validate the initial URL and every app-initiated load.
- Validate hostnames by exact host match against a locally configured allowlist when allowlist mode is enabled. Never use loose substring checks such as `endsWith("example.com")` without a proper label boundary.
- Handle top-level redirects deliberately. A navigation callback is not a complete interceptor for every subresource or app-initiated load.
- Keep Safe Browsing enabled. On a Safe Browsing hit, prefer returning to safety rather than bypassing the warning.
- Set cleartext traffic to false in the manifest or network security configuration.
- Set mixed content mode to `MIXED_CONTENT_NEVER_ALLOW`.
- On TLS certificate errors, cancel the request. Never proceed through an SSL error.

### Web settings and native bridge
- Keep `allowFileAccess` and `allowContentAccess` disabled unless a documented, narrowly scoped feature requires otherwise.
- Do not enable deprecated file-URL universal access settings.
- Use AndroidX WebKit's `WebViewAssetLoader` for local app assets rather than exposing `file://` origins.
- JavaScript may be enabled for compatibility with modern exam sites, but JavaScript enablement does not justify exposing native methods.
- Do not expose `addJavascriptInterface()` to arbitrary external exam pages. Avoid privileged native bridges entirely in the first release.
- Do not load arbitrary `intent:`, `file:`, `content:`, `javascript:`, or custom schemes through generic intent forwarding.

### Uploads and downloads
- Handle file selection only through a deliberate `WebChromeClient.onShowFileChooser()` flow initiated by the page.
- Use Android's system document picker / Storage Access Framework. Do not request broad storage permissions.
- Treat MIME types and returned URIs as untrusted input; validate the returned URI and access grant.
- Downloads must require a user-visible action. Validate HTTPS and destination host, treat filename/type/length metadata as untrusted, and never auto-open arbitrary downloads.

## 6. Focus mode and device-management limits

- Fullscreen and immersive system-bar behavior are presentation features, not security boundaries.
- Screen pinning is user-exitable and must be described honestly.
- Managed Lock Task Mode requires an appropriately provisioned device and an authorized Device Policy Controller (DPC) allowlist.
- Do not claim that an ordinary app can universally prevent leaving the app on an unmanaged personal device.
- Preserve an accessible, documented exit and recovery path. Do not trap users who rely on assistive technology.

## 7. Scholarly evidence

The following studies support making accessibility a planned engineering and testing activity rather than a late visual polish step:

- Di Gregorio et al., *The making of accessible Android applications: an empirical study on the state of the practice* (2022). [DOI](https://doi.org/10.1007/s10664-022-10182-x). Reports that accessibility guidance is frequently overlooked in Android app practice.
- Chemnad & Othman, *Digital accessibility in the era of artificial intelligence—Bibliometric analysis and systematic review* (2024). [DOI](https://doi.org/10.3389/frai.2024.1349668). Identifies gaps across disability groups and argues for broader coverage than visual accessibility alone.
- Al-Razgan et al., *A systematic literature review on the usability of mobile applications for visually impaired users* (2021). [DOI](https://doi.org/10.7717/peerj-cs.771). Reviews mobile app usability research for visually impaired users.

These papers inform design priorities; they do not establish medical claims or prove that any particular ExambroDX implementation is conformant.

## 8. Primary implementation references

### Android
- [Accessibility design guidance](https://developer.android.com/design/ui/mobile/guides/foundations/accessibility)
- [Accessibility principles](https://developer.android.com/guide/topics/ui/accessibility/principles)
- [Accessibility testing](https://developer.android.com/guide/topics/ui/accessibility/testing)
- [WebView API](https://developer.android.com/reference/android/webkit/WebView)
- [WebSettings API](https://developer.android.com/reference/android/webkit/WebSettings)
- [WebView native bridge risks](https://developer.android.com/privacy-and-security/risks/insecure-webview-native-bridges)
- [Unsafe WebView file inclusion](https://developer.android.com/privacy-and-security/risks/webview-unsafe-file-inclusion)
- [Network security configuration](https://developer.android.com/training/articles/security-config)
- [WebChromeClient / file chooser](https://developer.android.com/reference/android/webkit/WebChromeClient)
- [Storage Access Framework](https://developer.android.com/training/data-storage/shared/documents-files)
- [Lock Task Mode](https://developer.android.com/work/dpc/dedicated-devices/lock-task-mode)

### W3C
- [WCAG 2.2 Recommendation](https://www.w3.org/TR/WCAG22/)
- [WCAG 2.2 Quick Reference](https://www.w3.org/WAI/WCAG22/quickref)
- [Mobile Accessibility at W3C](https://www.w3.org/WAI/standards-guidelines/mobile)
- [WCAG2Mobile draft note](https://www.w3.org/TR/wcag2mobile-22/)

## 9. Release gate

A release candidate must not be called accessibility-tested until the manual test matrix has been executed and results recorded for both the native shell and representative WebView exam pages. A release candidate must not be called kiosk-secure unless it has been tested on a device provisioned for managed Lock Task Mode. No security or accessibility claim may exceed the actual tested scope.


## Navigation-policy limitation

The exact-host checks are defense in depth, not a complete network isolation boundary. Android documents that `shouldOverrideUrlLoading` is not called for POST requests, and `shouldInterceptRequest` sees only the initial URL of a redirect chain. Service-worker requests also require separate handling. ExambroDX therefore does not promise to prevent every possible cross-origin request or redirect. The examination provider must enforce authentication, origin checks, session rules, and submission integrity on its own server.

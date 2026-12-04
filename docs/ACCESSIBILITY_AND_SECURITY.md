# ExambroDX — Accessibility and Browser Security Baseline

**Status:** Engineering baseline  
**Applies to:** Android 10+ (API 29), arm64-v8a, Kotlin host with GeckoView migration and Android System WebView fallback  
**Scope:** ExambroDX native shell and its handling of external examination websites

This document does not certify third-party exam websites as accessible.

## 1. Accessibility model

Accessibility has two independently testable surfaces:

1. **Native shell:** launch, URL entry, browser controls, dialogs, settings, loading/error states, focus mode, and exit/recovery.
2. **External exam content:** pages rendered by GeckoView or Android System WebView. Their semantics, keyboard support, contrast, and assessment accommodations are primarily controlled by the exam-site operator.

ExambroDX must not claim that an accessible native shell makes every loaded examination page accessible. Provide a clear, documented way to exit or recover.

## 2. Native UI requirements

- Use scalable Android text units and honor system font/display scaling.
- Do not clip, overlap, or hide essential controls at enlarged text sizes.
- Target WCAG 2.2 AA contrast: at least 4.5:1 for ordinary text and 3:1 for large text.
- Never communicate status or errors through color alone.
- Every interactive control must expose a meaningful accessible name, role, state, and action.
- Keep TalkBack traversal order aligned with visual and task order.
- Avoid gesture-only actions and focus traps.
- Native touch targets should be at least 48 × 48 dp.
- Important state changes must have a visual/textual equivalent; audio must never be the only signal.
- Respect system animation/reduced-motion preferences where applicable.

## 3. Browser-engine accessibility

- Test GeckoView and System WebView separately with TalkBack, Switch Access, keyboard/D-pad, text scaling, and orientation changes.
- Do not assume equivalent accessibility behavior between engines.
- Do not disable user zoom or text scaling as a blanket compatibility shortcut.
- Preserve platform accessibility services and browser content semantics.
- Test representative exam pages; document page-level issues without claiming that the browser shell can repair inaccessible assessment content.
- Do not inject scripts to rewrite exam content, inspect answers, or silently alter assessment workflows.

## 4. Browser security baseline

### Navigation and transport

- Accept only explicitly supported schemes; HTTPS is required for top-level exam navigation.
- Validate the initial URL and every top-level navigation, including redirects, in both engines.
- Use exact hostname matching against the locally configured allowlist. Never use loose substring checks.
- Keep TLS errors fail-closed; never offer a proceed-through-certificate-error action.
- Keep cleartext traffic disabled and mixed content blocked.
- Keep Safe Browsing / Gecko content blocking enabled where supported by the selected engine version.
- A top-level allowlist is not a complete subresource firewall; external pages may load their own resources.

### Web settings and native bridge

- Keep arbitrary local file access disabled.
- Do not enable deprecated file-URL universal access settings.
- Use AndroidX WebKit's WebViewAssetLoader for local app assets in the System WebView fallback rather than exposing file:// origins.
- JavaScript may be enabled for compatibility with modern exam sites, but do not expose privileged native JavaScript bridges to arbitrary external pages.
- Do not generically forward intent:, file:, content:, javascript:, or custom schemes.

### Uploads, downloads, and permissions

- Handle file selection only through a deliberate user-mediated document picker flow.
- Treat MIME types, returned URIs, filenames, and response metadata as untrusted input.
- Downloads must require a user-visible action and a documented destination policy.
- Mediate camera, microphone, geolocation, notifications, and other web permissions through native UI; deny by default unless a legitimate exam workflow and user consent justify the request.

## 5. Engine fallback and session integrity

- Choose the engine at startup or before the exam session begins.
- Do not switch engines silently after a page has loaded or an exam session is active.
- GeckoView and System WebView do not share cookies, site storage, cache, or guaranteed page/session state.
- If the selected engine fails during an active session, show an explicit recovery state. Do not silently reload the exam in another engine.
- Preserve an accessible exit and recovery path.

## 6. Focus mode and device-management limits

- Fullscreen and immersive system-bar behavior are presentation features, not security boundaries.
- Screen pinning is user-exitable.
- Managed Lock Task Mode requires an appropriately provisioned device and authorized Device Policy Controller (DPC).
- Do not claim that an ordinary app can universally prevent leaving the app on an unmanaged personal device.
- Do not trap users who rely on assistive technology.

## 7. Primary implementation references

### Android
- [Accessibility design guidance](https://developer.android.com/design/ui/mobile/guides/foundations/accessibility)
- [Accessibility testing](https://developer.android.com/guide/topics/ui/accessibility/testing)
- [WebView API](https://developer.android.com/reference/android/webkit/WebView)
- [WebView native bridge risks](https://developer.android.com/privacy-and-security/risks/insecure-webview-native-bridges)
- [Unsafe WebView file inclusion](https://developer.android.com/privacy-and-security/risks/webview-unsafe-file-inclusion)
- [Storage Access Framework](https://developer.android.com/training/data-storage/shared/documents-files)
- [Lock Task Mode](https://developer.android.com/work/dpc/dedicated-devices/lock-task-mode)

### Mozilla
- [GeckoView consumer quick start](https://firefox-source-docs.mozilla.org/mobile/android/geckoview/consumer/geckoview-quick-start.html)
- [GeckoView architecture](https://firefox-source-docs.mozilla.org/mobile/android/geckoview/contributor/geckoview-architecture.html)
- [GeckoView API reference](https://mozilla.github.io/geckoview/javadoc/mozilla-central/)

### W3C
- [WCAG 2.2 Recommendation](https://www.w3.org/TR/WCAG22/)
- [WCAG 2.2 Quick Reference](https://www.w3.org/WAI/WCAG22/quickref)
- [Mobile Accessibility at W3C](https://www.w3.org/WAI/standards-guidelines/mobile)

## 8. Release gate

A release candidate must not be called accessibility-tested until the manual matrix has been executed on both supported engines and representative exam pages. A release candidate must not be called kiosk-secure unless it has been tested on a device provisioned for managed Lock Task Mode. Claims must not exceed the tested scope.

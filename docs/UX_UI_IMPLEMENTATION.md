# ExambroDX Native UI System

## Design intent
The application is a focused exam browser, not a promotional landing page. Keep the page viewport dominant and keep browser actions predictable. Avoid decorative animation while an exam page is active.

## Primary navigation
The native bottom navigation contains five destinations:
1. **Home** — HTTPS address entry, QR scanning, browser viewport, loading state, and Back/Forward/Reload.
2. **Setting** — exact-host allowlist and website-data cleanup. The Flutter diagnostics entry point is shown only in the optional tools flavor.
3. **UA** — restore the Android System WebView default User-Agent or apply a user-supplied custom User-Agent string.
4. **Cr/Ip (Create / Import)** — choose an examination file through Android's system document picker, or save the current valid HTTPS address as a local shortcut.
5. **About** — application scope, platform and renderer attribution, AGPL-3.0-only license, warranty notice, privacy/security boundaries, and third-party notice location.

The bottom bar remains visible across destinations. The WebView is hosted only on Home so settings and file selection do not overlay exam content. Switching tabs must not destroy the WebView instance or alter the current page/session.

## Visual tokens
| Token | Value | Use |
|---|---|---|
| Primary | #2457C5 | Main actions and focus indication |
| Ink | #14213A | Primary text |
| Muted ink | #46546A | Supporting status text |
| Surface | #F8F9FC | Light application surface |
| Dark surface | #101827 | System bars / dark chrome |
| Border | #D7DEEA | Dividers and field boundaries |
| Danger | #B42318 | Security and connection errors |

## Layout rules
- Preserve a native toolbar and native URL field; the WebView remains the main flexible content region.
- Keep essential actions discoverable without gesture-only interaction.
- Browser actions must have a minimum 48 dp touch height.
- Status messages must use text, not color alone, and should be announced politely.
- Support system font scaling. Do not hard-code text size in pixels.
- On narrow displays, allow secondary actions to wrap or scroll instead of compressing labels.
- Do not overlay browser controls on top of exam content.
- Use clear disabled states when Back/Forward are unavailable.
- Keep all five bottom destinations labelled; do not rely on glyphs alone.

## Interaction model
1. Ready: URL field and Open action are available.
2. Loading: progress is shown and announced without repeated noisy updates.
3. Loaded: page viewport gets priority; navigation remains available.
4. Blocked/error: explain the reason and the recovery action.
5. Session cleanup: confirm destructive website-data removal and explain that the local host list remains.
6. File import: use Android's document picker; do not request broad storage permissions.
7. User-Agent: default is the system WebView value; custom values apply to subsequent requests and may require a reload.
8. QR scanning: use the Google Code Scanner API through Google Play services. The app does not request camera permission; the scanner processes images on-device and returns decoded barcode data. If Google Play services or its scanner module is unavailable, show an actionable message and retain manual HTTPS entry as the fallback.

## Theme behavior
The native theme selector exposes eight independent profiles: IPS Black, AMOLED Black, Super AMOLED Black, Light, High Contrast, Black Normal, Dynamic Color System, and Follow App Default. Their color schemes are defined in `AppearanceTheme.kt` and the selection is persisted locally. Dynamic Color falls back to the app's stable light/dark palettes when unavailable.

These are app visual profiles, not claims about the physical display panel. Language and accessibility support preferences remain independent from appearance. Supported app locales are en-US, en-GB, id-ID, and ms-MY; see docs/LOCALIZATION_AND_TERMINOLOGY.md for dictionary authorities and terminology rules. Theme changes must not reload or clear the active WebView session.

- Respect Android system font scaling and high-contrast preferences where available.
- Keep a consistent focus indicator and semantic state across every palette.
- Validate contrast for every text, component, state, and surface pairing; Dynamic Color must also be checked.
- Do not automatically switch theme while an active exam page is being used.
- Avoid forced animation and flashing.

## Acceptance checks
- 200% font scaling: no clipped native action labels.
- TalkBack: heading, URL field, browser controls, progress and status are announced in logical order.
- Keyboard/D-pad: all native controls can be reached and activated.
- Small screen: WebView retains usable height and actions remain reachable.
- Error state: reason and next action are visible without relying on color.
- Bottom navigation: each destination can be reached with touch and accessibility services.
- Tab switching: WebView retains its current URL and history.
- UA: default restoration and custom value application are tested against representative exam pages.
- Import: cancellation, persistable URI grants, display name, and unsupported file handling are tested.
- QR: valid HTTPS payloads open through the existing URL policy; non-HTTPS/invalid payloads are rejected; cancellation and unavailable Google Play services leave manual entry available.

## Native .edx create / import

The Cr/Ip destination creates and imports the native `.edx` package format. Create uses Android's Save Document flow and a user-entered package password. Import uses Android's Open Document flow, checks the `.edx` extension, asks for the password, authenticates AES-256-GCM, and validates the v1 manifest locally. Passwords are not saved.

The Create flow supports adding multiple single-choice questions before encryption. Import authenticates and validates the question document. A native exam session renders question prompts and choices, accepts short-answer input, and locks answers after local submission. Session answers remain in memory and are not uploaded or graded. See [EDX_FORMAT_V1.md](EDX_FORMAT_V1.md).


## Build variants and package footprint

- `standard` is the default distribution target. It contains the native Kotlin/Compose browser and EDX workflow without bundling the Flutter engine or diagnostics Activity.
- `tools` is an opt-in engineering variant. It adds the Flutter Add-to-App diagnostics surface and its Pigeon bridge.
- The standard variant is built and tested independently so diagnostic tooling cannot inflate the ordinary exam-browser package.
- Build standard outputs with `assembleStandardDebug`, `assembleStandardRelease`, and `bundleStandardRelease`. Build the optional diagnostics APK with `assembleToolsRelease`.

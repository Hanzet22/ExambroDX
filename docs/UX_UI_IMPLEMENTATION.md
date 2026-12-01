# ExambroDX Native UI System

## Design intent
The application is a focused exam browser, not a promotional landing page. Keep the page viewport dominant and keep browser actions predictable. Avoid decorative animation while an exam page is active.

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

## Interaction model
1. Ready: URL field and Open action are available.
2. Loading: progress is shown and announced without repeated noisy updates.
3. Loaded: page viewport gets priority; navigation remains available.
4. Blocked/error: explain the reason and the recovery action.
5. Session cleanup: confirm destructive website-data removal and explain that the local host list remains.

## Theme behavior
- Respect Android system font scaling and high-contrast preferences where available.
- Keep a consistent focus indicator and semantic state across light/dark surfaces.
- Do not automatically switch theme while an active exam page is being used.
- Avoid forced animation and flashing.

## Acceptance checks
- 200% font scaling: no clipped native action labels.
- TalkBack: heading, URL field, browser controls, progress and status are announced in logical order.
- Keyboard/D-pad: all native controls can be reached and activated.
- Small screen: WebView retains usable height and actions remain reachable.
- Error state: reason and next action are visible without relying on color.


## Launcher identity and intro motion
- The supplied logo is packaged as an Android adaptive launcher icon with separate foreground and background layers.
- AndroidX SplashScreen provides the native Android 12+ launch surface; a short 240 ms icon fade/scale exit transitions into the native browser.
- The Manim video is a separately rendered branding preview, not a blocking video on every app launch. The exam interface remains quick to reach.
- Loading state exposes Stop; Back and Forward are disabled when their WebView history actions are unavailable. The URL field uses URI keyboard semantics and supports the Go action.

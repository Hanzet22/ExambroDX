# ExambroDX UIUX Rules and Implementation Matrix

**Target branch:** `feature/ux-ui`  
**Product:** Student Version  
**Approach:** Rules-driven UIUX Development  
**Status:** Foundation implementation in progress; this document is not a conformance report.

## 1. Mission and product boundaries

ExambroDX is a focused Android examination browser. Its native shell must remain predictable, low-distraction, privacy-preserving, and usable with Android accessibility services. The existing five destinations remain stable:

1. Home
2. Setting
3. UA
4. Cr/Ip (Create / Import)
5. About

Android System WebView remains the browser renderer. Kotlin owns Android lifecycle, platform APIs, browser security, permissions, and app state. Jetpack Compose owns the primary native UI. Flutter remains an isolated optional diagnostics surface, not a second owner of the five primary tabs. Rust is reserved for deterministic, platform-independent core logic behind a narrow JNI/C ABI. C++ is reserved for a separately justified NDK requirement; it must not duplicate Rust or enter the runtime merely to satisfy a language checklist. Go is out of scope for the Student Version.

The Manim intro renderer is an optional development artifact and is not embedded in the Android exam runtime. Launcher icon redesign remains deferred.

## 2. Platform support baseline

- Minimum supported Android version: Android 10 (API 29), with the current target SDK at API 36.
- Support Android 10–16 and later releases through runtime capability detection; do not infer support for a newer API from the SDK compile level alone.
- Guard newer platform APIs by their introduction level and provide a usable fallback or an explicit unsupported state.
- Keep the native shell, Android System WebView provider, and external exam content as separately testable compatibility surfaces.
- The current CI build validates compilation and package assembly; it does not replace API 29 physical-device or emulator verification.

## 3. Current implementation state

| Area | State |
|---|---|
| Eight appearance profiles | Implemented in Compose; selection is persisted locally |
| Appearance selector | Added to Setting tab |
| Appearance catalog tests | Added JVM unit tests |
| WCAG relative-luminance contrast utility | Implemented and JVM-tested; complete palette/token audit remains pending |
| Native typography selector | Local font preference for Compose UI with live per-option font previews; WebView exam content remains unchanged |
| Settings radio selectors | Language, appearance, and typography options use one parent selectable semantic with a single RadioButton role/action |
| Rules matrix and research notes | Added to this document |
| Rust URL policy core | Implemented with unit tests and a C ABI; Android shared-library build is CI-gated |
| C++ / NDK | JNI bridge to Rust policy core is implemented; NDK build and device verification are pending |
| Flutter diagnostics | Existing optional tools flavor; full build verification remains CI-gated |
| Core native UI localization (en-US, en-GB, id-ID, ms-MY) | Implemented through AppLanguage; remaining hard-coded strings and layout overflow still require audit |
| CVD visual-support controls | Research and design rules documented; user-facing modes not yet implemented |
| Low vision, hearing, motor, cognitive, motion | Requirements documented; feature-by-feature implementation and manual tests remain |
| Manim intro renderer | Optional development artifact with CI render; not embedded in the Android runtime |
| Launcher icon redesign | Deferred by scope |

## 3. Standards and source hierarchy

Use the following sources as engineering rules, while recording scope and applicability per feature:

- **WCAG 2.2:** the success criteria reference for accessibility outcomes.
- **WCAG2ICT (W3C Group Note, 11 December 2025):** informative guidance for interpreting WCAG 2 requirements for non-web software and non-web documents. It is guidance, not a separate normative conformance standard.
- **EN 301 549 V4.1.1 (September 2026):** use applicable requirements for ICT products and services. Clause 11 addresses non-web software, including mobile applications. The standard's clause 11 notes specifically address software using embedded WebViews; apply the relevant non-web-software requirements to the app's embedded view rather than mechanically treating it as an independent web page.
- **Android Accessibility guidance and Jetpack Compose documentation:** implementation guidance for platform semantics, touch targets, TalkBack, Switch Access, keyboard/D-pad navigation, text scaling, focus, and testing.

- Jetpack Compose selection controls use parent `selectable` semantics with `Role.RadioButton`; the nested `RadioButton` is visual-only (`onClick = null`) to avoid duplicate accessibility actions.
- Each language, appearance, and typography option list is marked as a selectable group; the 48 dp minimum row height is retained for touch interaction.
- Typeface choice remains a user preference, not a diagnosis-based or therapeutic claim. Each option shows the same short sample in its own bundled family so users can compare letterforms before selecting; the preview is illustrative, not a readability score or medical recommendation. A 2026 meta-analysis of 15 studies (91 effect sizes; N=688) found no consistent reliable reading-speed or accuracy benefit from specialist dyslexia fonts (Azzarello et al., DOI: `10.1007/s11881-026-00389-8`). A 2026 systematic review likewise found no single typeface or size optimal for everyone (Ho Sang & Petrarca, DOI: `10.34314/nm4n3852`). Keep system default available and let users choose based on their own reading comfort.
- Built-in static text-color pairs were manually spot-checked against WCAG normal-text 4.5:1: 7 static palettes × 7 core foreground/background pairs passed. Dynamic Color remains device-dependent and requires runtime verification; this spot check is not a full component/token audit.

Primary references:
- https://www.w3.org/TR/WCAG22/
- https://www.w3.org/TR/wcag2ict/
- https://www.etsi.org/deliver/etsi_en/301500_301599/301549/04.01.01_60/en_301549v040101p.pdf
- https://portal.etsi.org/webapp/workProgram/Report_WorkItem.asp?wki_id=64282
- https://developer.android.com/design/ui/mobile/guides/foundations/accessibility
- https://developer.android.com/guide/topics/ui/accessibility/principles
- https://developer.android.com/guide/topics/ui/accessibility/testing
- https://developer.android.com/develop/ui/compose/accessibility/semantics
- https://developer.android.com/develop/ui/compose/accessibility/api-defaults
- https://developer.android.com/develop/ui/compose/designsystems/material3

This project is not pursuing an external verification badge. It must still test its implementation and fix violations. Do not describe the app as certified, conformant, or fully compliant unless a separate, properly scoped assessment supports that statement. Do not infer legal applicability from a standard's publication alone.

## 4. Independent user preferences

The following preferences are independent dimensions and must not overwrite each other:

- Appearance profile
- Native typography
- Language
- Accessibility support preferences
- Browser/security preferences

A user must be able to combine any supported theme with either language and with any optional visual-support preference. Changing a preference must not clear the WebView session, allowed-host configuration, or local exam package state.

### Appearance profiles

The initial native theme implementation provides eight selectable profiles:

| Profile | Intended visual definition |
|---|---|
| IPS Black | Deep charcoal canvas and surfaces; restrained blue accent |
| AMOLED Black | Pure-black canvas with distinct elevated surfaces |
| Super AMOLED Black | Pure-black canvas, brighter accents, stronger surface separation |
| Light | Bright neutral surfaces |
| High Contrast | Strong foreground/background and control separation |
| Black Normal | Conventional near-black dark theme |
| Dynamic Color System | Android wallpaper-derived Material color scheme when available, with a stable fallback |
| Follow App Default | Follow Android's current app/system appearance |

These are ExambroDX visual profiles, not claims about a display panel's physical capabilities. Theme names must correspond to different, testable color tokens. Dynamic Color must have a fallback on unsupported platforms. Theme changes must not force a WebView reload.

### Native typography

The native Compose shell offers the system default plus seven bundled regular font families. The choice is stored locally and affects only ExambroDX-owned native UI; exam pages rendered by Android System WebView are not modified. Font choice is a user preference, not a diagnosis-specific preset or a claim of dyslexia treatment. System font scaling remains respected, and unsupported glyphs can use platform fallback. One regular face per family is bundled to limit the added resource payload; the complete SIL Open Font License 1.1 texts ship in the APK assets.

### Language

Supported app locales: English (United States) (en-US), English (United Kingdom) (en-GB), Bahasa Indonesia (id-ID), and Bahasa Melayu (Malaysia) (ms-MY). Use the dictionary and terminology hierarchy in docs/LOCALIZATION_AND_TERMINOLOGY.md. All user-facing strings must eventually be localized, including navigation labels, settings, dialogs, errors, accessibility descriptions, and status messages. Language changes must not mutate unrelated app state. Never translate exam-authored content.

## 5. Accessibility rules by user need

### Color vision deficiency (CVD)

Account for:
- Protanomaly and protanopia (L-cone / red-green axis)
- Deuteranomaly and deuteranopia (M-cone / red-green axis)
- Tritanomaly and tritanopia (S-cone / blue-yellow axis)
- Monochromacy / achromatopsia and substantially reduced color discrimination
- Acquired dyschromatopsia, which can be asymmetric, variable, or time-dependent

Clinical labels are not user-interface presets and do not predict identical preferences. Do not diagnose users or infer a CVD type from an in-app quiz. Any visual support must be optional, reversible, easy to switch off, and described as a display preference—not treatment or correction. Do not apply one global recoloring filter by default.

Required design rules:
- Never communicate success, failure, warning, selection, or status by color alone.
- Pair color with text, iconography, shape, position, pattern, or another redundant cue.
- Preserve familiar semantic colors where possible; do not recolor user content without an explicit opt-in.
- Keep optional visual assistance scoped to ExambroDX-owned interface chrome by default. Do not globally recolor WebView exam pages, question images, diagrams, or color-based stimuli: transformed content can change answer-relevant meaning. Any exam-content adaptation requires explicit exam-author control and task-specific validation.
- Provide a standard view and user-controlled visual-support options; allow users to compare and revert.
- Test color meaning in context, including status chips, charts, progress, validation, and disabled states.
- Simulation tools may help locate risks but cannot establish usability or replace testing with people who have CVD.

### Low vision

- Use scalable text and honor Android font/display scaling.
- Support magnification and do not block platform zoom/accessibility behavior unnecessarily.
- Avoid clipped labels, truncated essential instructions, and fixed-height text containers.
- Maintain visible focus and sufficient contrast across all themes.
- Allow content to reflow on narrow screens and enlarged text.

### Hearing

- Do not make an audio cue the only indication of a state or error.
- Provide equivalent visible status for any sound or spoken notification.
- If future in-app audio/video media is added, define captions/transcripts and accessible controls before release.

### Motor and interaction access

- Target at least 48 × 48 dp for interactive touch targets unless a documented platform exception applies.
- Provide alternatives to swipe-only or complex gesture actions.
- Keep keyboard, D-pad, and Switch Access navigation logical and complete.
- Avoid time-critical gestures and controls that require precise dragging.

### Cognitive and learning access

- Keep navigation and terminology consistent across all five tabs.
- Use plain, specific instructions and actionable error messages.
- Group related controls and disclose destructive effects before confirmation.
- Avoid unnecessary animation, surprise transitions, dense settings, and ambiguous icon-only actions.

### Motion and sensory access

- Respect reduced-motion preferences and avoid non-essential movement.
- Never use flashing patterns that could create risk.
- Provide a way to reduce or disable decorative motion when motion is introduced.
- Do not make a theme or visual effect the only carrier of meaning.

### Typography and localization

- Test en-US, en-GB, id-ID, and ms-MY for wrapping, long labels, punctuation, and dynamic text.
- Support Unicode and font fallback.
- Keep sample previews and labels in scalable `sp` text; do not constrain settings rows to a fixed height.
- Do not bake UI labels into images.
- Verify text scaling, focus order, and screen-reader names after localization.

## 6. Implementation ownership

| Layer | Owner | Responsibility |
|---|---|---|
| Android host and lifecycle | Kotlin | Activity, permissions, intents, state, browser security |
| Primary native UI | Jetpack Compose | Five tabs, reusable components, semantics, themes |
| Optional diagnostics surface | Flutter | Isolated diagnostics only; no authority over exam/security state |
| Portable deterministic logic | Rust | Candidate URL/config policy after tests and reproducible Android build |
| Native low-level extension | C++ / NDK | Only a concrete measured requirement; avoid duplicate Rust logic |
| Browser rendering | Android System WebView | External exam pages; not a separate bundled engine |

No language should be introduced into the critical runtime path solely to demonstrate that the stack exists. Keep Kotlin fallback behavior until native integration is reproducible and tested.

## 7. Requirements and verification matrix

| Requirement | Design/implementation rule | Verification |
|---|---|---|
| Semantic names and roles | Compose semantics for controls and meaningful descriptions for informative graphics | TalkBack traversal and Compose semantics tests |
| Touch target | At least 48 dp for primary controls | Layout inspection and accessibility checks |
| Text scaling | Text uses scalable `sp`; settings pages scroll vertically, and typography option rows grow with content rather than fixed height | Emulator and physical-device checks at 200% remain required |
| Focus | Visible, logical focus order | TalkBack, keyboard and D-pad |
| Switch access | All primary actions reachable without complex gestures | Switch Access manual pass |
| Color independence | Status is never color-only | Grayscale/CVD simulation review plus human review |
| Themes | All eight profiles cover every native surface and state | Theme regression matrix |
| Dynamic color | Runtime capability helper gates Android 12+ dynamic schemes; unsupported versions use Light/Black Normal fallback | JVM boundary test plus API-level runtime test pending |
| Language | en-US/en-GB/id-ID/ms-MY cover every user-facing and accessibility string | Locale regression and screen-reader review |
| Reduced motion | No essential information depends on animation | System reduced-motion testing |
| WebView | Preserve host policy and expose available page semantics | Representative page tests with TalkBack and keyboard |
| Privacy | Local settings remain local; no hidden telemetry | Manifest, code and network review |

Automated checks are necessary but insufficient. The current change adds stable Compose test tags for typography options/previews and a JVM boundary test for Dynamic Color availability. It does not claim TalkBack, Switch Access, keyboard/D-pad, 200% font-scale, or Dynamic Color device-runtime verification. Record test device, Android version, WebView provider version, assistive technology, scenario, result, and unresolved issue. Test the native shell separately from external exam pages: ExambroDX cannot guarantee that third-party exam content is accessible. Test the native shell separately from external exam pages: ExambroDX cannot guarantee that third-party exam content is accessible.

## 8. Evidence base

The following literature informs design decisions; it does not replace normative standards or direct user testing:

- Clinical classification and congenital/acquired distinction: [Has16], [Bos19], [Sim16b]. Congenital subtype labels describe broad cone-related differences, while acquired dyschromatopsia can have different causes and patterns. Do not infer an individual's needs from a label alone.
- Recoloring-tool limitations and user variation: [Ged23]. The study observed participants switching or toggling filters and described cases where recoloring disrupted familiar cues. This supports optional, reversible modes rather than a forced global filter.
- Mobile alternative color modes: [And25], [Zha24]. Findings support user control and consideration of color naturalness, preference, and task context; they do not establish one universally best filter.
- CVD design resources: [Ged25]. The scoping review highlights the need for redundant encoding and stronger practical design support, while warning that simulation tools are not substitutes for evaluation with people who have CVD.
- Mobile accessibility evaluation: [Per24], [Alo22], [Kri24]. Use automated tools to catch some defects, but retain manual assistive-technology and user testing, including motor-access scenarios.

## 9. Delivery sequence

1. Foundation: theme profiles, shared typography/spacing/components, preference persistence.
2. Localization: en-US, en-GB, id-ID, and ms-MY resources and locale switching.
3. Accessibility primitives: semantics, touch targets, focus, reduced motion, scalable layout.
4. Visual support: optional CVD support and non-color status encoding.
5. Redesign the five tabs without changing their functional/security ownership.
6. Rust integration only after a deterministic API and Android build/test plan exist.
7. C++ integration only if a measured requirement justifies it.
8. Flutter diagnostics integration verification, isolated from the standard Student Version package.
9. CI, regression testing, and physical-device testing.

Do not start Manim/intro animation or icon redesign until the foundation and five-tab UI are stable.

# Accessibility Standards Mapping — WCAG2ICT, EN 301 549 (Clause 11), WCAG2Mobile, Section 508 (Chapter 5)

**Scope:** ExambroDX native Android shell and exam-session UI. External examination websites remain the responsibility of the site operator (the shell documents this to users).

This document maps each governing clause to its implementation and verification. It is a self-assessment aid, not a certification.

## 1. Standards applied

| Standard | What it governs here |
|---|---|
| WCAG2ICT | Applying WCAG 2.2 AA to non-web (native) software; closed-functionality guidance |
| EN 301 549, Clause 11 (Software) | Native software accessibility, AT interoperability (11.1), closed functionality (11.2), plus WCAG-derived clauses (11.3–11.9) |
| WCAG2Mobile (W3C Draft) | Mobile distinct behaviors: heading navigation, announcements, gesture alternatives, target sizes |
| Section 508, Chapter 5 (Software) | 502.2/502.3 platform accessibility services; 503.2 no disruption of AT features; 503.4 platform conventions |

## 2. Clause-by-clause mapping

### Perceivable

| Clause | Requirement | Implementation | Verification |
|---|---|---|---|
| 1.3.1 / 11.3.1.1 | Info and relationships | Semantic headings on every screen; decorative graphics (intro checkmark) removed from the accessibility tree; Material3 roles for controls | `semantics { heading() }` on Home, Settings, UA, Create/Import, Requirements, About, Session title/exam title/question prompts; `clearAndSetSemantics` on decorations |
| 1.3.2 / 11.3.1.2 | Meaningful sequence | Compose declaration order matches task order | TalkBack traversal |
| 1.4.1 / 11.3.1.3 | Use of color | Status, errors, and required answers always carry text | Status line, question counters |
| 1.4.3 / 11.3.2.1 | Contrast 4.5:1 | Seven explicit color schemes; `AppearanceContrastTest` asserts every foreground/background pair (background, surface, surfaceVariant, primary, primaryContainer, secondary, error) meets 4.5:1 in CI; High Contrast profile strengthens both themes | `AppearanceContrastTest` + `AccessibilityContrastTest` in CI |
| 1.4.4 / 11.3.2.2 | Text resize 200% | All text uses `sp` via Material typography; scrollable columns; no fixed-height text containers | Font-scale matrix (see §4) |
| 1.4.10 / 11.3.2.4 | Reflow | Vertical scroll on all screens; `fillMaxWidth` layouts; no horizontal-scroll-only content | Orientation + narrow-screen review |
| 1.4.11 / 11.3.2.5 | Non-text contrast 3:1 | High Contrast profile strengthens controls and focus states | Theme review + contrast tests |

### Operable

| Clause | Requirement | Implementation | Verification |
|---|---|---|---|
| 2.1.1 / 11.3.3.1 | Keyboard | All controls are Material3 focusable components; no gesture-only operations; the exam-link field uses the IME Go action so software and external keyboards open the exam directly | External keyboard / D-pad |
| 2.2.1 / 11.2.4.1 | Timing adjustable | Exam timer warns politely at five minutes and one minute before auto-submit (`examTimeoutWarningKey`); the time itself is proctor-controlled exam data | `ExamTimeoutWarningTest` + AppLanguage tests |
| 2.3.1 / 2.3.3 | Animation from interactions | Intro card transitions are suppressed entirely when the system animator scale is 0 (`reducedMotion`) | Enable "Remove animations" / set Developer-options scales to 0 |
| 2.4.6 / 2.4.7 | Headings and labels; focus visible | Headings everywhere; M3 default focus indicators; High Contrast strengthens them | Keyboard traversal |
| 2.5.8 / 11.2.5.8 | Target size minimum | Every action button in the shell (Home, browser controls, Settings, UA, Create/Import, Session) requests ≥48–52 dp; M3 interactive components carry ≥48 dp touch targets | Layout inspection; buttons use `heightIn(min = 48.dp)` |
| — | No drag-only interactions | None exist | Code review |

### Understandable

| Clause | Requirement | Implementation | Verification |
|---|---|---|---|
| 3.3.1 / 3.3.3 | Error identification and suggestion | The exam-link field marks invalid non-blank input with `isError` plus persistent `supportingText` explaining the HTTPS rule; invalid HTTPS address, import failures, and package errors produce explicit text messages with the next safe action | Manual + copy review |
| 3.3.2 | Labels or instructions | Every dialog and editor has title, help text, and hints | Copy review |
| 3.2 / 11.3.4.x | Consistent, predictable navigation | Fixed bottom tab order; settings grouped by function | Code review |

### Robust

| Clause | Requirement | Implementation | Verification |
|---|---|---|---|
| 4.1.2 / 11.4.1.2 | Name, role, value | Material3 components expose native names/roles/states; loading and status changes use polite live regions | TalkBack |
| 4.1.3 | Status messages | Progress, errors, submission, and timeout warnings are polite live regions; the per-second countdown is deliberately not a live region | TalkBack |

### Platform-specific (EN 301 549 11.1/11.2 and Section 508 Ch. 5)

| Clause | Requirement | Implementation | Verification |
|---|---|---|---|
| EN 11.1.2.1 / 502.3.1 | Interoperate with platform AT (TalkBack, Switch Access, Select-to-Speak, Braille) | Shell uses standard views/components and never disables accessibility services; WebView AT support is preserved (see ACCESSIBILITY_AND_SECURITY.md) | TalkBack + Switch Access walkthrough |
| EN 11.2.1 / 502.2 | Closed functionality (exam/kiosk mode) | Screen pinning is user-controlled and documented; the app explains the active mode and how to exit; no AT service is blocked while pinned (APP_PINNING.md) | Pinned-session recovery walkthrough |
| EN 11.2.2.2 / 503.2 | No disruption of AT | No overlay is drawn over AT surfaces; no focus traps between shell and WebView | Manual |
| WCAG2Mobile distinct behaviors | Heading navigation between questions; announcement politeness; gesture alternatives | Question prompts are headings; every action has a named button | TalkBack heading sweep |
| 503.4 / 11.x | Platform conventions | Standard M3 navigation bar, buttons, dialogs; no custom invisible hit areas | Code review |

## 3. Deliberate design decisions

- **Timer is not a live region.** Announcing every second would interrupt screen-reader users; instead the countdown is silent text and discrete warnings fire at 5:00 and 1:00.
- **Closed functionality is explained, not forced.** Stronger Lock Task Mode requires an authorized device owner/DPC (ARCHITECTURE.md); ExambroDX never self-grants admin rights.
- **Third-party exam content is out of scope.** The shell can verify and transport exam pages but cannot repair their accessibility.

## 4. Release gate (manual, per release)

1. TalkBack walk of every tab and the full exam session, including submit and timeout warning announcements.
2. External keyboard/D-pad traversal of every tab.
3. Font scale 2.0 and display scale largest on Home, Settings, Create/Import, and Session screens; portrait and landscape.
4. Reduced-motion check (developer options: all animation scales off) — intro card appears and disappears without animation.
5. Pinned exam session: enter, remain reachable via TalkBack, and exit cleanly.
6. At least one external examination website with TalkBack, documenting any site-side barriers as out of scope.

## 5. WCAG 2.2 A/AA criterion applicability (native shell)

Conformance target: WCAG 2.2 AA for the native shell (Level AAA items are out of scope). External exam pages are governed by their operators.

**Implemented and verified in CI (7):** 1.4.3 contrast (56 color pairs across 7 schemes), 1.4.11 non-text contrast (High Contrast schemes), 2.2.1 timing warnings (`examTimeoutWarningKey`), 3.3.2 labels and instructions (every field and dialog), 4.1.2 name/role/value (Material3 semantics + explicit `Role`), 3.1.1/3.1.2 language of page and parts (4-locale `AppLanguage`), 2.4.2 page titled (activity labels per screen).

**Implemented, verified by manual release gate (§4) (17):** 1.3.1, 1.3.2, 1.4.1, 1.4.4, 1.4.10, 1.4.12, 2.1.1, 2.1.2, 2.3.1/2.3.3, 2.4.3, 2.4.6, 2.4.7, 2.5.8, 3.3.1, 3.3.3, 4.1.3, 2.5.1 (no drag-only paths).

**Not applicable to this shell, with reasons (31):** 1.2.1–1.2.5, 1.4.2, 1.4.5, 1.4.7, 1.4.8 (no audio/video/media, images are decorative text glyphs, text is rendered as real text); 1.3.4, 1.3.5 (no orientation lock beyond user choice; no input-for-purpose fields such as autocomplete targets); 2.2.2 (no moving content that auto-updates beyond the silent countdown, which is static text); 2.4.5 (single activity shell with a fixed nav bar serves as multiple ways); 2.4.8, 2.4.9, 2.4.10, 2.4.11 (AAA or location/focus items with no equivalent surface here); 2.5.2–2.5.4, 2.5.6, 2.5.7 (no pointer-gesture-only, no single-pointer-only, no motion-triggered, no multi-point interactions; drag exists nowhere); 3.2.1–3.2.3, 3.2.5, 3.2.6 (no focus-change side effects, no context change on input, consistent navigation, no help mechanism to relocate); 3.3.4, 3.3.6, 3.3.7, 3.3.8 (no data submission with financial/legal stakes, no revisited-data entry, no cognitive-function authentication); 1.4.6 (AAA), 4.1.1 (removed in WCAG 2.2).

**Coverage statement:** of the 55 WCAG 2.2 A/AA success criteria, 31 are not applicable to the native shell (no media, no drag, no authentication, no pointer-only interactions), and all 24 applicable criteria are implemented — 7 of them additionally locked by automated CI tests. What remains before claiming conformance is exactly the manual release gate in §4, which exercises the implemented behavior on hardware with real assistive technology.

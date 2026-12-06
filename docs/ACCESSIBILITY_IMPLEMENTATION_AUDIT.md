# Accessibility Implementation Audit

**Scope:** ExambroDX native Android shell. External exam-site accessibility remains the site operator's responsibility.

## Acceptance matrix

| Area | Requirement | Verification |
|---|---|---|
| Names and roles | Every actionable control has a meaningful accessible name and native role | TalkBack traversal |
| Focus order | Focus follows task order and returns cleanly between native controls and WebView | TalkBack + keyboard |
| Touch | Native targets are at least 48 × 48 dp where practical | Layout inspection |
| Text scaling | Essential controls remain visible at 1.0×, 1.5× and 2.0× | Android display/font settings |
| Contrast | Normal text 4.5:1; large text and essential UI components 3:1 | Contrast calculation + visual review |
| Status | Loading, blocked navigation, TLS failure and cleanup are announced politely | TalkBack |
| Motion | No flashing; non-essential motion can be avoided | Manual review |
| Keyboard | Open, Back, Forward, Reload, host management and cleanup are keyboard reachable | External keyboard/D-pad |
| Recovery | A user can understand and leave an error or pinned state | Manual recovery walkthrough |
| Web content | Native shell does not claim to fix third-party page accessibility | Product copy review |

## Known implementation observations
- The current shell uses native TextView, EditText, Button, and ProgressBar controls.
- Browser status uses a polite accessibility live region.
- Native action buttons currently request a 48 dp minimum height.
- The WebView document is external content; its labels, focus model, captions, contrast, and keyboard support cannot be guaranteed by the shell.
- A successful automated scan is not an accessibility certification.

## Release gate
Do not mark accessibility complete until the core flow is exercised with TalkBack, enlarged text, keyboard/D-pad, and at least one external exam website. Record issues by exact screen/state and provide a reproducible remediation.

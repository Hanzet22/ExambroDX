# Device State and Overlay Signal Boundaries

## Supported signal: obscured touch events
ExambroDX can inspect the Android flags attached to a touch event delivered to one of its own views:
- FLAG_WINDOW_IS_OBSCURED
- FLAG_WINDOW_IS_PARTIALLY_OBSCURED

The current feature rejects flagged DOWN events on native action buttons and reports the reason in the browser status line.

## What this does not detect
A normal application cannot reliably determine every other installed/running app, identify the owner of an overlay window, or guarantee that no overlay exists. The helper does not enumerate packages, inspect processes, query accessibility services, or run a background monitor.

## Power-off and force-stop
- A process cannot reliably execute application code at the exact moment the operating system powers off or force-stops it.
- A process may be killed without a final callback.
- If a later requirement needs interrupted-session recovery, use a small persisted session marker and perform fail-closed cleanup on the next app launch. Do not present this as live power-off detection.
- A user-initiated force-stop prevents normal app background work until the user launches the app again.

## Exam integrity boundary
These signals are advisory UI-integrity hints only. They must not automatically submit answers, change scores, invalidate an exam, accuse a student, or trigger punitive actions. A school should communicate its own exam policy and provide a human review path.

# EDX Zero-State Reset (ZSR)

> Status: design proposal  
> Branch: `ANTIGRAVITY-CHEATS`  
> Scope: ExambroDX Student Version and Proctor telemetry integration  
> Platform baseline: Android 10 (API 29) through Android 16 (API 36), with capability detection for later releases

## 1. Purpose

EDX Zero-State Reset (ZSR) is the post-exam lifecycle that closes an exam session and clears or releases temporary resources after a submission has been confirmed and the user exits the exam experience.

“Zero-state” applies to exam-scoped temporary state. It does **not** mean factory-resetting the app, deleting the user's personal settings, or revoking every Android permission granted to the application.

The application process must not be force-crashed or artificially killed. Android owns process lifecycle management; ExambroDX performs deterministic session cleanup and then exits the exam flow normally.

## 2. Lifecycle

1. **EXAM_ACTIVE** — an exam session is running.
2. **SUBMISSION_PENDING** — the user submitted, but server acknowledgement has not yet been confirmed.
3. **SUBMITTED_CONFIRMED** — the authoritative submission endpoint confirmed receipt.
4. **CLEANUP_PENDING** — the app is closing the exam session and releasing temporary resources.
5. **RESET_COMPLETED** — cleanup completed and the session is closed.
6. **CLEANUP_INCOMPLETE** — one or more cleanup operations could not be verified; safe retry is scheduled for the next app launch.

Cleanup must not erase the only recoverable copy of an unconfirmed submission. A network failure or process interruption must leave enough minimal state to retry or reconcile submission status.

## 3. Resources in scope

| Resource | Post-exam action |
|---|---|
| Exam session state | Close and clear |
| Temporary exam authentication token | Revoke remotely when supported, then remove locally |
| Temporary file URI references | Clear references after use |
| Persistable SAF URI grants | Release only grants that ExambroDX explicitly acquired and no longer needs |
| Non-persistable URI grants | Allow Android to manage their lifecycle |
| Exam-specific WebView state | Clear according to the documented exam data-retention policy |
| Temporary exam cache | Clear after confirming it is not needed for submission recovery |
| Exam-only settings | Restore the pre-exam values |
| Active telemetry session | Close and emit a final cleanup result |
| Submission receipt / audit record | Retain the minimal record required for verification and user history |

Do not clear personal preferences such as language, theme, accessibility settings, or unrelated user data.

## 4. Storage access model

Prefer Android's Storage Access Framework (SAF) for importing exam documents. Request access only to the selected document URI.

Use `takePersistableUriPermission()` only when access must survive beyond the temporary grant and the provider supports persistable grants. After the exam, call `releasePersistableUriPermission()` only for the exact URI and grant flags that the app previously persisted.

Do not request broad `MANAGE_EXTERNAL_STORAGE` access merely to import an exam file. Do not attempt to revoke permissions the app did not acquire or permissions that belong to the user's normal app configuration.

## 5. Proctor telemetry events

Emit minimal lifecycle events with a session identifier, event timestamp, app version, Android API level, and operation result:

- `EXAM_SUBMITTED`
- `SUBMISSION_CONFIRMED`
- `SESSION_CLOSED`
- `TEMP_FILE_ACCESS_RELEASED`
- `EXAM_TEMP_DATA_CLEARED`
- `RESET_COMPLETED`
- `CLEANUP_INCOMPLETE`

Telemetry must not include document contents, personal filenames, clipboard contents, screenshots, or unrelated device data. A cleanup event reports the result of an operation; it must not claim success when the operation was not verified.

## 6. Failure handling and recovery

- If submission is pending, preserve the minimal data needed to retry or query submission status.
- If the process is terminated unexpectedly, resume cleanup idempotently on the next launch.
- Each cleanup operation must be safe to retry.
- Record operation outcomes without storing sensitive document contents or unnecessary identifiers.
- If a permission release is unsupported or the grant was not persistable, report the correct outcome rather than treating it as a security failure.
- Provide a user-visible explanation when cleanup remains incomplete.

## 7. Suggested module boundaries

- `ExamSessionController` — session state machine and submission confirmation.
- `PermissionLifecycleManager` — tracks only temporary URI grants acquired by ExambroDX.
- `PostExamCleanupCoordinator` — idempotent cleanup orchestration and recovery.
- `TelemetryEventReporter` — privacy-minimized event reporting to Proctor Version.
- `ExamDataRetentionPolicy` — defines which submission receipts and history records remain.

Use Kotlin and Android platform APIs for lifecycle and permission handling. Rust/C++ should only be introduced where a concrete, reviewed native requirement exists; they are not needed to release Android URI permissions.

## 8. Acceptance criteria

- Cleanup starts only after submission confirmation, or follows a separately defined safe cancellation/recovery path.
- Only exam-scoped temporary resources are cleared.
- User preferences and unrelated permissions remain unchanged.
- Persisted URI grants are released only when ExambroDX acquired them and no longer needs them.
- Cleanup is idempotent and recoverable after process termination.
- Proctor receives an accurate final status: `RESET_COMPLETED` or `CLEANUP_INCOMPLETE`.
- No process crash or force-stop is used as a substitute for cleanup.
- Android API capability differences are handled through feature detection and explicit unsupported states.

---

**Design status:** Saved for review. This document does not claim implementation or Android permission behavior has been tested.

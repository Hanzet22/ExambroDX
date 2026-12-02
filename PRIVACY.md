# ExambroDX Privacy Notice

**Status:** Development draft  
**Product:** ExambroDX Android exam browser

## 1. What ExambroDX does

ExambroDX is a standalone Android application that opens examination websites selected by the user or exam organizer. It does not operate an ExambroDX account service, exam server, proxy, cloud storage, or analytics backend.

## 2. Data stored locally

ExambroDX stores the user's exact-host allowlist and optional screen-capture protection preference in Android app preferences. QR URL import decodes a user-selected image locally on the device and does not upload the image or decoded URL to an ExambroDX service. ExambroDX does not collect exam answers, credentials, or page contents into an analytics dataset or transmit them to an ExambroDX server. By default, Activity recreation saves the current HTTPS URL only when it has no query or fragment, plus the local allowlist; URLs with query/fragment data are omitted and must be re-entered. The page reloads and unsaved form inputs may be lost. Users can explicitly enable bounded WebView page-state restoration. When enabled, Android WebView may temporarily serialize page state, including form inputs and URL query/fragment data, into the Android saved-instance-state bundle, capped at 256 KiB. This remains within Android's local lifecycle restoration flow and is not sent to an ExambroDX service.

Android System WebView may store cookies, cache files, form data, SSL preferences, and website storage for external exam websites. These items are controlled by the external site and WebView. The native **Clear website data** action asks for confirmation and clears the WebView data categories described in the app.

The locally saved exact-host allowlist is retained when website data is cleared.

## 3. Network connections and external websites

Web content is requested directly by Android System WebView from the selected external examination website. That website and its operator may receive network information, account information, form submissions, and other data according to their own policies.

ExambroDX enables Android WebView Safe Browsing. The WebView provider and its security services may process security-related information under their own terms and privacy practices.

ExambroDX does not proxy, inspect, or upload exam content to an ExambroDX server. The current app does not collect a hidden focus-loss log, keystroke profile, screen recording, biometric identifier, or continuous audio/video stream. Screen pinning, managed Lock Task Mode, and optional `FLAG_SECURE` are limited platform controls and are not represented as guarantees against cheating or circumvention.

## 4. Permissions

The current Android manifest requests internet access for loading external exam websites. ExambroDX does not request camera, microphone, location, contacts, SMS, call-log, or broad storage permissions.

WebView camera, microphone, and geolocation permission requests are denied by default. User-selected attachments are opened through Android's system document picker; only the selected content URI is returned to the requesting page.

Downloads are currently disabled.

## 5. Third-party services and platform components

The app uses Android System WebView and Android platform APIs. Their behavior, security updates, and privacy practices are governed by their respective providers. External examination websites are independent third parties and are not operated by ExambroDX.

## 6. User controls

- Review and edit the local exact-host allowlist.
- Cancel file selection.
- Use the confirmation-gated **Clear website data** action.
- Exit fullscreen or screen-pinning modes using the documented Android controls.

## 7. Changes and contact

This notice may change as the application develops. Security or privacy questions should be reported through the private reporting method described in [SECURITY.md](SECURITY.md).

This is a development-stage notice and should be reviewed before a public release.

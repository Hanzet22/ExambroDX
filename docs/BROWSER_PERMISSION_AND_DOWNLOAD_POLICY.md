# Browser permission and download policy

## Web permissions

ExambroDX denies all WebView-originated device permission requests by default. This includes camera, microphone, and geolocation access. The application does not declare camera, microphone, or location permissions in the Android manifest.

A future permission feature must be implemented as an explicit native flow:
1. Check the exact requesting origin against the locally configured host policy.
2. Map each requested WebView resource to the minimum Android runtime permission.
3. Explain the requested capability in native UI.
4. Obtain user approval and Android runtime permission where required.
5. Grant only the requested resource subset and only for the active request.
6. Deny on cancellation, timeout, navigation away, Activity teardown, or any mismatch.

Do not grant permissions based only on a page-provided display name. Do not silently remember grants across unrelated origins.

## Downloads

The WebView download listener currently blocks all downloads and displays a user-visible explanation. This is intentional: delegating a download to Android DownloadManager can follow redirects beyond the original URL, so validating only the initial host is not enough to enforce ExambroDX's exact-host policy.

Downloads may be enabled only after a redirect-aware implementation:
- Require an explicit user action before starting.
- Require HTTPS on every redirect hop.
- Validate each redirect destination against the current exact-host allowlist.
- Reject userinfo, non-default ports, unsupported schemes, and excessive redirect chains.
- Do not forward WebView cookies or authentication headers to a different origin.
- Sanitize the suggested filename and never auto-open downloaded files.
- Show progress, destination, and completion/failure state accessibly.
- Keep downloads disabled when redirect validation cannot be guaranteed.

## File selection

WebView file selection uses Android's Activity Result API with the system document picker. Only read-only `MODE_OPEN` and `MODE_OPEN_MULTIPLE` requests are supported; folder selection and save/write modes are cancelled. Returned URIs must use the `content://` scheme, must not point to an ExambroDX-owned authority or provider UID, and must carry a read grant for the app process. The application does not request broad storage permissions or implicitly launch a camera for capture requests. WebView content URL access remains disabled as a separate security setting. Android documents this as blocking direct `content://` resource loading; the exact interaction with the file-upload callback must be validated on physical System WebView versions before a release claim is made. Do not globally enable content URL access just to work around an unverified upload issue.

## Security posture

A permission request or download callback from page content is untrusted input. No page JavaScript bridge is exposed. No exam answers, credentials, cookies, or page contents are sent to native Rust code.

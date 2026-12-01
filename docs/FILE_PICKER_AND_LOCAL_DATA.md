# File selection and local website data

## File selection

Exam pages may request an attachment through the WebView file chooser. ExambroDX handles this with Android's system document picker through the Activity Result API:

- The page can request a file chooser, but it cannot browse storage directly.
- The user selects the file in Android's picker.
- Only returned \`content://\` URIs are passed back to WebView.
- The picker requests openable documents and respects accepted MIME types.
- Multi-select is enabled only when the page requests it.
- Cancellation and Activity teardown return a null result to the pending WebView callback.
- Capture requests do not implicitly launch a camera; camera support remains a separate feature.
- WebView camera and microphone permission requests are denied by default.
- Downloads are currently blocked with a user-visible explanation until redirect-aware host validation is implemented.

See [Browser permission and download policy](BROWSER_PERMISSION_AND_DOWNLOAD_POLICY.md) for the security requirements before either capability is enabled.

The application does not request broad storage permissions. URI access is limited to the user-selected document grant.

## Clear website data

The native **Clear website data** action requires explicit confirmation and clears WebView cookies, cache, history, form data, SSL preferences, and Web Storage. This may sign the user out of external exam websites. The local exact-host allowlist and ExambroDX preferences are retained. The operation is local to the device.

## Security boundaries

- HTTPS and exact-host policy remain required for top-level navigation.
- File and content URL access from arbitrary page scripts remains disabled.
- No JavaScript-to-native bridge is exposed.
- The document picker does not make the selected document trustworthy; external-site upload handling remains the responsibility of the site and the user.
- This is user-mediated attachment selection, not a general file manager.

## Validation still required

- Test single and multiple file inputs on API 31 and a current Android release.
- Test cancellation and Activity recreation while the picker is open.
- Verify cookies, Web Storage, and cache are removed while allowed-host preferences remain.
- Verify TalkBack announcements and focus order around the new controls.

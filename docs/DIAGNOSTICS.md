# Local diagnostics and privacy

ExambroDX includes a local **Device and WebView diagnostics** panel to help users report compatibility problems and help maintainers identify the Android/WebView environment.

## Fields shown

- ExambroDX version and version code
- Android release and API level
- Supported ABI list
- Android System WebView provider package and version
- Rust JNI policy availability (or Kotlin fallback)
- Safe Browsing enabled state
- Bounded WebView saved-state feature availability
- WebView file/content URL access state
- A concise TLS-validation limitation notice

## Data deliberately excluded

The report does not include device serial numbers, IMEI, Android ID, advertising identifiers, account names, exact device location, URLs, browsing history, allowed-host entries, cookies, exam answers, credentials, or page contents.

The information is generated locally. It is not transmitted to an ExambroDX server because ExambroDX has no telemetry or diagnostics backend.

## Copying and sharing

The user must explicitly choose **Copy details**. Android's clipboard is then used so the user can review and share the report manually. The user should inspect copied information before posting it publicly; Android version, ABI, and WebView provider version are technical environment details that can still help distinguish a device configuration.

Diagnostics are not a remote support channel and do not grant ExambroDX access to the device.

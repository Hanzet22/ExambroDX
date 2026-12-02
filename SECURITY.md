# Security Policy

## Scope

This policy covers the ExambroDX application and code in this repository.

## Reporting a vulnerability

Please do not publish exploitable details in a public issue. Use GitHub's private vulnerability reporting feature if it is enabled for this repository. If it is unavailable, contact the repository owner through the contact method listed on the GitHub profile and request a private security-reporting channel.

Include the affected version or commit, Android version, device/ABI, reproduction conditions, and potential impact. Do not include real student records, passwords, exam answers, or other personal data.

## Security design commitments

- No ExambroDX server, account database, or cloud telemetry.
- HTTPS-first navigation; cleartext traffic is not enabled by default.
- No JavaScript bridge exposed to arbitrary exam pages.
- Web permissions are denied by default; camera/microphone requests are not granted.
- Downloads are blocked until redirect-aware exact-host validation is implemented.
- File chooser handling is explicit and uses the system document picker; download handling remains disabled by policy until safe redirect validation exists.
- Local browsing data can be cleared by the user.
- Security controls must use documented Android APIs and must not claim to make a device tamper-proof.
- TLS errors surfaced by Android WebView are cancelled; this callback is not an independent X.509 validation engine. See [TLS and certificate-validation limitations](docs/TLS_AND_CERTIFICATE_LIMITATIONS.md).

## Responsible disclosure

Please allow maintainers reasonable time to investigate and prepare a fix before publicly disclosing a vulnerability. This project cannot guarantee a response time while it is under active development.

# Contributing to ExambroDX

Thank you for considering a contribution.

## Before opening a change

1. Read the [product specification](docs/PRODUCT_SPECIFICATION.md) and [architecture](docs/ARCHITECTURE.md).
2. Search existing issues and pull requests to avoid duplicate work.
3. Keep changes focused and explain the user-visible impact.
4. Do not add a backend, account flow, cloud dependency, hidden telemetry, or unrelated permissions without first proposing a specification change.

## Engineering expectations

- Keep the Android UI native.
- Keep browser rendering isolated behind a dedicated browser component.
- Validate external URLs and prefer HTTPS.
- Request Android permissions only at the moment a feature needs them.
- Never expose privileged native APIs to arbitrary page JavaScript.
- Avoid logging exam URLs, form contents, credentials, or other sensitive browsing data.
- Add tests for parsing, URL policy, state transitions, and native boundaries where practical.
- Document any new native dependency and its license.

## Pull requests

A pull request should include:

- What changed and why.
- Device / Android version tested.
- Build and test commands used.
- Screenshots for meaningful UI changes, if appropriate.
- Security and privacy impact.
- License notices for any copied or adapted third-party code.

Do not submit copied code from another project unless its license permits the intended use and the required notices are preserved.

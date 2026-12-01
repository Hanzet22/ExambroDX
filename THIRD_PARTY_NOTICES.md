# ExambroDX third-party notices

**Status:** Preliminary direct-dependency inventory; verify against the resolved Gradle and Flutter dependency graphs before each release.

## ExambroDX application

- ExambroDX core source: GNU Affero General Public License v3.0 only (AGPL-3.0-only). See [LICENSE](LICENSE).
- Copyright and warranty terms are stated in the repository license. Third-party components are not relicensed by the ExambroDX license.

## Direct platform and UI dependencies

| Component | Role | License / notice |
|---|---|---|
| AndroidX libraries | Android lifecycle and Activity integration | Apache License 2.0 |
| Jetpack Compose UI and Material 3 | Native application interface | Apache License 2.0 |
| Kotlin | Application language and runtime support | Apache License 2.0 |
| Flutter SDK | Separate diagnostics surface | BSD 3-Clause (Flutter project license) |
| Android System WebView | External exam-page renderer | Supplied and updated by the Android device/provider; consult the installed provider's notices |

## Attribution and scope

- Android System WebView is not a separately bundled ExambroDX browser engine. Its implementation and update channel are controlled by the device/provider.
- Transitive dependencies may carry additional licenses and notices not listed in this preliminary direct-dependency table.
- Before publishing a release APK, regenerate the resolved dependency inventory, inspect every transitive license, and package all required notices and license texts with the distribution.
- Do not imply that ExambroDX is endorsed by Android, Google, Flutter, or any examination provider.

This file is an engineering inventory, not legal advice or a claim that the release dependency audit is complete.
- kotlinx.serialization JSON: Apache License 2.0.
- Dart `meta` package: BSD 3-Clause License.

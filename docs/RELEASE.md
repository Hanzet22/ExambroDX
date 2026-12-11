# ExambroDX Release Guide

How to cut a production release of the student application to GitHub Releases.

## One-time setup: release signing

Releases must be signed or devices will refuse to install the APK. The signing
key never touches the repository — it travels exclusively through GitHub
Actions secrets.

### 1. Generate a keystore (once, keep it forever)

On any machine with a JDK 17+ installed:

```bash
keytool -genkeypair -v \
  -keystore exambrodx-release.keystore \
  -alias exambrodx \
  -keyalg RSA -keysize 4096 -validity 10950 \
  -storetype PKCS12
```

You will be prompted for a keystore password and a key password (they may be
the same). Store the keystore file and both passwords in a password manager —
**losing the keystore means losing the ability to update the app for existing
installations.** Android treats a different signing key as a different app.

### 2. Configure four repository secrets

`Settings > Secrets and variables > Actions > New repository secret`:

| Secret | Value |
| --- | --- |
| `EXAMBRODX_KEYSTORE_BASE64` | `base64 -w 0 exambrodx-release.keystore` output |
| `EXAMBRODX_KEYSTORE_PASSWORD` | Keystore password from step 1 |
| `EXAMBRODX_KEY_ALIAS` | `exambrodx` (or your chosen alias) |
| `EXAMBRODX_KEY_PASSWORD` | Key password from step 1 |

`app/build.gradle.kts` picks these up through the `EXAMBRODX_KEYSTORE_FILE`,
`EXAMBRODX_KEYSTORE_PASSWORD`, `EXAMBRODX_KEY_ALIAS` and
`EXAMBRODX_KEY_PASSWORD` environment variables. Without them the release build
stays unsigned and the release workflow publishes it as a **pre-release** with
a warning instead of a production release.

## Cutting a release

1. Confirm `main` is green on [Android CI](https://github.com/Hanzet22/ExambroDX/actions).
2. Confirm the version in `app/build.gradle.kts` (`versionName`, `versionCode`)
   matches the intended release.
3. Tag and push:

   ```bash
   git tag v1.0.0
   git push origin v1.0.0
   ```

4. The [Release workflow](../.github/workflows/release.yml) then:
   - builds the ARM64 `deviceStandard` release APK (R8 minified + resource
     shrunk) and the matching AAB,
   - signs both when the keystore secrets are configured,
   - generates `SHA256SUMS.txt` integrity checksums,
   - publishes a GitHub Release with all artifacts attached.

The workflow can also be run manually from the Actions tab
(`workflow_dispatch`), but only a tag push produces a tagged release.

## Verifying a download

```bash
sha256sum -c SHA256SUMS.txt
```

## Artifact matrix

| Artifact | Purpose |
| --- | --- |
| `app-device-standard-release.apk` | Installable student app, ARM64, Android 12+ |
| `app-device-standard-release.aab` | Play Store upload bundle |
| `SHA256SUMS.txt` | Integrity checksums for the artifacts above |

The `ci` ABI flavor (x86_64, GeckoView renderer, `.ci` application ID suffix)
and the Flutter `tools` diagnostics flavor are CI/diagnostic-only and are never
published as releases.

## Production readiness checklist

- [x] R8 minification and resource shrinking enabled for release builds
- [x] `allowBackup` disabled; no debuggable release build type
- [x] Single launcher entry (`crash-recovery` entry activity)
- [x] No device-admin or device-owner permissions anywhere
- [x] Zero-State Reset wipes app data after each exam session
- [x] Accessibility: WCAG 2.2 A/AA applicable criteria implemented (see
      `docs/ACCESSIBILITY_STANDARDS_MAPPING.md`)
- [x] Release gating documented in `docs/ACCESSIBILITY_STANDARDS_MAPPING.md`
- [ ] Keystore secrets configured (first release only — see above)

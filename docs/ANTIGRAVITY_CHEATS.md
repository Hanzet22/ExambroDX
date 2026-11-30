# ANTIGRAVITY CHEATS — ExambroDX Security Architecture

> Status: design proposal / implementation roadmap  
> License: repository remains GNU AGPL-3.0  
> Scope: Android standalone exam client and a future Proktor component

## 1. Goals and security model

Keep ExambroDX source code public under AGPL-3.0 while making official builds, exam-session data, and policy enforcement verifiable.

The design follows Kerckhoffs's principle: security must not depend on hiding source code. It relies on protected private keys, authenticated release processes, explicit trust boundaries, and layered validation.

This is defense in depth, not a promise that a fully compromised Android device or a locally modified offline client can never bypass a check.

### Protected assets

- Proktor session-signing private key.
- Official release-signing keystore and credentials.
- Integrity and provenance of release artifacts.
- Exam session identifiers, policies, validity windows, and anti-replay state.
- Student privacy and the availability/accessibility of the exam.

### Threat assumptions

The design considers repackaged APKs, modified clients, forged or expired session data, replayed tokens, accidental exposure of build credentials, and runtime tampering.

A determined attacker with control of the device may patch local checks, inspect public keys, instrument the process, or alter local state. Offline clients cannot independently prove their own integrity to an external authority. High-assurance decisions therefore require an independently trusted verifier or controlled exam environment.

## 2. Secrets and key separation

Never commit production private keys, keystores, passwords, or encryption keys.

| Material | Location | Public? |
|---|---|---|
| Android release keystore | Protected CI secret / secure signing service | No |
| Keystore and key passwords | CI secret store | No |
| Proktor Ed25519 private key | Proktor-side secure storage / managed secret store | No |
| Proktor verification public key | App source or generated public configuration | Yes |
| Android signing certificate SHA-256 | Build configuration / trusted release metadata | Yes |
| Salt and nonce | Protocol data, generated per use | Usually yes |
| Encryption key | Secure key storage / key-management system | No |

A salt is not a substitute for a secret key. Do not hardcode production encryption keys in the APK. Avoid putting production secrets into build logs, artifacts, caches, or pull-request workflows from untrusted forks.

Use separate keys for Android package signing, session signing, and any data encryption. Define key rotation and revocation procedures before production deployment.

## 3. Official build and package identity

The Android client may compare its installed package signing-certificate digest against the expected release identity. On Android, obtain signing information through platform APIs and pass only the required result to the native layer.

Important limitations:

- A certificate digest is an identifier, not a secret.
- A modified APK normally has a different signer, but a local check can itself be patched.
- A self-check is a detection signal, not remote proof of integrity.
- Do not embed a private signing key or attempt to hide the expected public certificate digest.

Where supported by the deployment environment, use a platform-backed integrity attestation or an independently controlled verification step. Treat its availability and trust guarantees as deployment-specific; do not make it a mandatory dependency for the standalone offline mode without an explicit product decision.

## 4. Signed exam-session tokens

Use Ed25519 for the initial Proktor-to-client session-signing protocol unless compatibility or platform constraints establish a reason to choose another reviewed signature scheme.

- Proktor signs session payloads with a private key that never ships in the student APK.
- ExambroDX verifies signatures using a pinned public key.
- Sign a deterministic, versioned serialization. Do not sign ambiguous JSON text without a canonicalization rule.
- Reject unknown critical fields, malformed encodings, unsupported versions, and invalid signatures.
- Keep key identifiers (kid) to support rotation.
- Never accept a token merely because its fields look plausible.

Suggested payload fields:

| Field | Purpose |
|---|---|
| version | Protocol version |
| kid | Public-key identifier |
| session_id | Unique exam session |
| exam_id | Exam identity |
| issued_at | Issuance time |
| expires_at | Expiry time |
| nonce | Unique unpredictable session value |
| policy_version | Version of exam policy |
| audience | Intended application / deployment |
| device_binding | Optional, only if privacy and recovery implications are justified |

### Replay and offline constraints

A nonce and validity window help identify replay, but an offline client has no globally shared state to prove a token has never been used elsewhere. Persisting local consumption state can reduce accidental reuse on that installation, but local state can be reset or modified.

If strict single-use enforcement or cross-device replay prevention is required, it needs an online or otherwise independently trusted authority. Document the reduced guarantees of offline mode.

## 5. Runtime integrity and policy enforcement

Implement runtime checks as layered signals, not as a single all-or-nothing anti-cheat switch.

Potential signals include:

- Package signer mismatch.
- Unexpected application build identity.
- Invalid or expired session signature.
- Unsupported policy version.
- Clock rollback or suspicious time inconsistency.
- Unexpected runtime/debug configuration where relevant.
- Local exam-policy state inconsistency.

For each signal:

1. Define what it detects and what it cannot detect.
2. Assign severity and a documented response.
3. Record a minimal, privacy-preserving event.
4. Avoid collecting unrelated personal data.
5. Provide a clear recovery path for false positives and device failures.

Do not automatically accuse a student of cheating based on one heuristic. Prefer a reviewable event and a proportionate policy response.

## 6. Release hardening

For release builds:

- Enable R8 minification and resource shrinking where compatible.
- Keep explicit R8 rules for JNI entry points, reflection, serialization, and required framework classes.
- Strip unnecessary native debug symbols from distributable binaries while retaining private symbol files for debugging.
- Keep native libraries aligned with Android's supported page-size requirements.
- Sign release artifacts in a protected CI environment.
- Generate checksums and provenance metadata for every release.

Obfuscation and symbol stripping increase analysis cost but do not prevent reverse engineering, hooking, or binary patching. They must not be treated as the security boundary.

## 7. CI and repository hygiene

Recommended CI controls:

- Use GitHub Actions Secrets or a dedicated signing service for release credentials.
- Restrict production signing to trusted release workflows and protected environments.
- Do not expose secrets to workflows triggered by untrusted pull requests.
- Pin third-party actions to reviewed immutable revisions.
- Apply least-privilege workflow permissions.
- Avoid printing secret values or derived sensitive material.
- Scan commits and artifacts for accidentally committed credentials.
- Produce release checksums and a machine-readable build manifest.
- Keep signing and session keys separate, with documented rotation and incident response.

Public source code and public verification keys are compatible with AGPL-3.0. Production credentials are operational secrets, not source-code dependencies.

## 8. AGPL-3.0 compatibility

This security architecture does not change the repository's license. Keep the repository and covered modifications under AGPL-3.0, preserve required notices, and provide corresponding source when the license requires it, including applicable network-interaction obligations.

Do not use obfuscation, secret configuration, or build separation as a pretext to withhold source code that AGPL-3.0 requires to be available. Private operational keys and credentials are distinct from the corresponding source code.

Review bundled third-party libraries and their licenses independently before distributing release APKs.

## 9. Suggested module boundaries

Keep security responsibilities separate from the Python animation runtime.

- Kotlin Android layer: package signing identity, lifecycle integration, user-visible security state, and platform APIs.
- Rust core: narrowly scoped token parsing and signature verification, with a small audited interface.
- Proktor component: private-key custody, token issuance, key rotation, and session policy.
- CI/release pipeline: protected signing, artifact provenance, checksums, and release metadata.
- Exam policy layer: consistent, testable policy decisions and recovery behavior.

Do not put Proktor private-key material in Rust code shipped to students. Rust is not a secret-storage mechanism.

## 10. Verification and rollout plan

### Phase A — specification

- [ ] Define threat model and offline-mode guarantees.
- [ ] Define canonical token serialization and versioning.
- [ ] Define key identifiers, rotation, revocation, and recovery.
- [ ] Define privacy-preserving security event schema.
- [ ] Review AGPL-3.0 and third-party dependency obligations.

### Phase B — cryptographic protocol

- [ ] Add Ed25519 verification tests using published test vectors.
- [ ] Test valid, invalid, truncated, malformed, expired, and unsupported tokens.
- [ ] Test key rotation and unknown key identifiers.
- [ ] Test replay handling and explicitly document offline limitations.
- [ ] Fuzz token parsing and enforce strict input-size limits.

### Phase C — Android integration

- [ ] Add package signer identity checks through Android APIs.
- [ ] Add a small Kotlin/Rust boundary with validated inputs.
- [ ] Add runtime integrity signals with documented false-positive handling.
- [ ] Add R8 rules and release-only symbol stripping.
- [ ] Verify ARM64 native library packaging and page-size compatibility.

### Phase D — release security

- [ ] Configure protected CI signing.
- [ ] Verify secrets are unavailable to untrusted PR workflows.
- [ ] Generate checksums and build provenance.
- [ ] Test release artifact verification from a clean environment.
- [ ] Perform security review before enabling enforcement in production.

### Acceptance criteria

- No production private key or password exists in Git history, APK contents, logs, or public artifacts.
- Student APK contains only public verification material.
- Token verification rejects malformed, altered, expired, and incorrectly signed payloads.
- Offline-mode limitations are visible in documentation and product policy.
- Runtime heuristics do not independently label a student as a cheater.
- Release builds remain reproducible enough to audit and are signed through a protected process.
- AGPL-3.0 notices and corresponding-source obligations remain intact.

## 11. Non-goals

This design does not claim to make client-side anti-cheat impossible to bypass. It does not provide covert surveillance, collect unrelated personal information, or guarantee that a compromised device is trustworthy. It does not merge or replace the separate Python animation runtime work.

---

**Branch:** ANTIGRAVITY-CHEATS  
**Document:** docs/ANTIGRAVITY_CHEATS.md  
**Status:** Architecture saved; implementation and security review remain pending.

# Cohere Mini North Code — Always-on CI Analysis and Failure Repair

The Android CI workflow starts an **always-on analysis job in parallel with the Android build** for pushes and same-repository pull requests targeting the feature/ux-ui head branch. It reviews the exact change set from the beginning of CI and publishes a Markdown report in the workflow summary and as an artifact. Fork pull requests are excluded because repository secrets are not exposed to them.

A separate failure-repair job remains available after Android build or emulator recovery failures. It performs a second diagnosis using the actual failed-job logs and may propose a tightly bounded source patch.

## Required repository Actions configuration

**Repository Actions Variables** (Settings → Secrets and variables → Actions → Variables):

- COHERE_BASE_URL: HTTPS Cohere API base URL, e.g. `https://api.cohere.ai/v2`. The scripts append `/chat` automatically.
- COHERE_MODEL: deployed Mini North Code model identifier (e.g. `north-mini-code-1.0`).

**Repository Actions Secrets** (same page → Secrets):

- COHERE_API_KEY (or COHERE_APIKEY): API key for that endpoint.
- GH_PAT or GH_TOKEN: fine-grained token with contents:write. Required only by failure repair so its commit can trigger another Actions run.

Legacy secret aliases `COHERE_ENDPOINT`, `COHERE_MODEL_NAME`, and `COHERE_MODEL` remain supported as fallbacks.

Secret values are never printed. The always-on analyzer sends a bounded, redacted Git diff to the configured Cohere endpoint. It does not send CI logs because those do not exist at workflow start. The failure-repair job sends a bounded failed-log excerpt only after a failure.

## CI lifecycle

1. At workflow start, cohere-ci-analysis and android start independently.
2. Mini North Code reviews changed code and CI/build configuration for correctness, compile risks, Android/Compose usage, Rust/Flutter integration, security/privacy, accessibility, runtime risks, and regressions.
3. The report is written to the GitHub Actions step summary and uploaded as an artifact named exambrodx-cohere-ci-analysis-<run-id>.
4. Android unit tests, lint, builds, and emulator crash-recovery continue independently; the analysis job does not block or gate them.
5. If Android or emulator checks fail, cohere-failure-repair collects actual failed-job logs for a second diagnosis.
6. Repair accepts only a small unified diff for allowlisted source paths. Workflow files, Gradle build configuration, CI helper scripts, binary patches, renames, and out-of-scope paths are rejected.
7. A validated patch is committed and pushed. The branch push starts another CI run. A commit containing [cohere-auto-fix] cannot start another automatic repair cycle.

## Safety and limitations

- Always-on analysis is read-only: it cannot edit files, commit, or change CI status.
- It starts in parallel and is not a dependency of the Android build.
- Failure repair remains failure-only and is the only Cohere component with write permission.
- Pushes and same-repository PRs on feature/ux-ui are supported; fork PRs are excluded.
- One automatic repair attempt is allowed per failure chain, including when push and PR workflows both run.
- Findings are advisory, not a guarantee that CI will pass.

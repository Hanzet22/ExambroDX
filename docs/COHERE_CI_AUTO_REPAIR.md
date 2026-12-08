# Cohere Mini North Code — CI Failure Repair

The Android CI workflow includes an opt-in failure-repair job for pushes to
`feature/ux-ui`. It runs only after the Android build or emulator recovery
jobs fail.

## Required repository Actions secrets

Configure these exact secret names in the repository's Actions secrets:

- `COHERE_ENDPOINT`: full HTTPS Cohere-compatible chat endpoint URL (not just
  the host/base URL).
- `COHERE_API_KEY`: API key for that endpoint.
- `COHERE_MODEL_NAME`: deployed model identifier for Mini North Code.
- `GH_PAT` or `GH_TOKEN`: a fine-grained token with `contents: write` on this repository. This is required because commits pushed with the default `GITHUB_TOKEN` do not trigger another Actions workflow run.

Secret values are never printed by the workflow. The checker sends a bounded
excerpt of failed-job logs to the configured endpoint.

## Repair lifecycle

1. Android CI finishes with a failure on a push to `feature/ux-ui`.
2. The checker retrieves failed-job logs with the GitHub CLI.
3. Mini North Code is asked for a unified diff, with logs treated as untrusted
   input.
4. The repair script accepts only a small diff touching allowlisted source
   directories. Workflow files, Gradle build configuration, CI helper scripts,
   binary patches, renames, and out-of-scope paths are rejected.
5. The patch must pass `git apply --check`; then it is committed and pushed.
6. The branch push starts Android CI again. A commit containing
   `[cohere-auto-fix]` cannot start another automatic repair cycle.

The checker does not run arbitrary model-generated shell commands. If the
endpoint is unavailable, credentials are missing, or no safe patch is returned,
the repair job fails with a diagnostic and leaves source files unchanged.

## Scope and limitations

- Push events only; pull-request events do not receive write permissions.
- Only `feature/ux-ui` is eligible.
- One automatic repair attempt is allowed per CI failure chain.
- This is an assisted repair mechanism, not a guarantee that the next CI run
  will pass. Review the generated commit and CI result before merging.

# RIDER AutoFix — End-to-end setup and runbook

RIDER AutoFix collects failed Android CI evidence and submits one guarded repair task to GitHub Copilot coding agent. Copilot is instructed to repair production code, preserve tests, and open a PR without merging.

## Automatic trigger
- The workflow listens for completed `Android CI` runs.
- Automatic handoff runs for failed `push` runs on `main` and failed `pull_request` runs, except the `rider-autofix-e2e` setup PR and Copilot repair branches (`copilot/` and `copilot-swe-agent/`). The custom agent is instructed to use the `copilot/rider-autofix-<source-run-id>` prefix, preventing its own failed PR CI from recursively spawning another repair task.
- `workflow_dispatch` accepts a numeric failed run ID for a deliberate manual retry.
- A failed source run is identified by its exact run ID and commit SHA.

## One-time repository setup required
1. Enable GitHub Actions for the repository.
2. Enable Copilot coding agent for this repository and ensure the account has an eligible paid Copilot plan. The repository must expose Copilot as an assignable agent.
3. Add an Actions repository secret named `COPILOT_USER_TOKEN`. It must be a **user-to-server token** (fine-grained PAT or supported OAuth/GitHub App user-to-server token). GitHub's Copilot assignment API does not accept a GitHub Actions `GITHUB_TOKEN` or a GitHub App installation/server-to-server token.
4. The workflow's built-in `GITHUB_TOKEN` creates and deduplicates the issue using the repository-level `issues: write` permission. `COPILOT_USER_TOKEN` is used only for the Copilot coding-agent assignment endpoint; it must be a supported user-to-server token with access to this repository and the Copilot coding-agent feature. Do not paste the token into chat, source files, issue text, or logs.
5. The token's user must have Copilot coding-agent access. A token alone does not grant Copilot plan entitlement or enable the feature.

## What the workflow does
1. Resolves and validates the exact failed source run.
2. Collects failed/cancelled job metadata and available logs; redacts common credential patterns.
3. Uploads `rider-autofix-context-<run-id>` as a 14-day artifact.
4. Searches all issue states for the unique marker `rider-autofix-source-run:<run-id>`. If one exists, it reuses that issue instead of creating another.
5. If no issue exists, creates one issue and assigns `copilot-swe-agent[bot]` with custom agent `rider-autofix`, passing exact run ID, commit SHA, artifact name, and repair instructions.
6. The Copilot agent reads `.github/agents/rider-autofix.agent.md`, investigates the exact source commit and compares the finding with current `main`. If already fixed on `main`, it verifies and reports without an empty PR; otherwise it commits a repair to a `copilot/` branch and opens a PR. It must not merge.
7. The workflow writes a summary with the source run, SHA, artifact, issue, and handoff state.

## Least privilege
- Evidence collection uses only `actions: read` and `contents: read` from the workflow token.
- The user-to-server token is used only in the Copilot handoff step. It is not written to artifacts or summaries.
- No workflow receives permission to merge PRs or change repository settings.
- The handoff job is limited to 20 minutes and API calls use bounded retries.

## Timeouts and failure behavior
- The 20-minute timeout bounds evidence collection and issue assignment only. The Copilot cloud agent runs independently under GitHub's service and plan limits; this workflow cannot force-stop or guarantee a remote agent runtime deadline.
- Missing `COPILOT_USER_TOKEN` is a hard, explicit blocker after the diagnostic artifact is uploaded.
- HTTP 401/403/404/422 responses are surfaced as authentication, permission, feature/entitlement, or validation blockers; they are not retried indefinitely.
- Transient API failures receive bounded retries.
- If Copilot is unavailable, the failed source run and diagnostic artifact remain available for manual review.
- No automatic merge is ever performed.

## Manual activation
Use Actions -> RIDER AutoFix -> Run workflow and enter the failed Android CI run ID. The run must have conclusion `failure`. The workflow will reuse an existing issue for that run or create/assign exactly one.

## Current known prerequisite status
The `COPILOT_USER_TOKEN` Actions secret is present in the repository workflow environment. A previous run reached GitHub's issue-creation endpoint and returned HTTP 403 (`Resource not accessible by personal access token`). The workflow has since been changed so the repository-scoped `GITHUB_TOKEN` creates/deduplicates issues, while `COPILOT_USER_TOKEN` is used only for the Copilot agent-assignment request. This separates ordinary issue-write access from the user-to-server Copilot assignment requirement. The new assignment path still needs a fresh workflow run to confirm whether the token is accepted. If it returns 401/403, the token's supported type/access or Copilot coding-agent entitlement must be corrected; do not recreate or rename the existing secret.

## Agent instructions
See `.github/agents/rider-autofix.agent.md`.

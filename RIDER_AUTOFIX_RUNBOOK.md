# RIDER AutoFix — Setup and Runbook

RIDER AutoFix is a guarded repair workflow for Phone AuditorR. It combines a CI failure collector with the repair instructions in `.github/agents/rider-autofix.agent.md`.

## What this setup provides
- Watches completed **Android CI** runs and collects failed-job logs.
- Stores the diagnostic bundle as a GitHub Actions artifact named `rider-autofix-context-<run-id>`.
- Gives a Browser/Coding Agent a strict, repeatable root-cause and repair procedure.
- Requires a separate repair branch and pull request; it does not silently push fixes to `main`.

## What it does not do by itself
A GitHub Actions workflow cannot reason about Kotlin source or generate a safe code patch without an AI coding-agent runtime. This repository setup does **not** contain an AI model, browser session, or model credential. The Browser/Coding Agent must be launched in an environment that can read the repository and the diagnostic artifact. Do not add an API key or model credential to source code.

## Activation
1. Review and merge the setup pull request into `main`. The diagnostic workflow uses the `workflow_run` event and therefore must exist on the default branch to receive Android CI completion events.
2. Confirm GitHub Actions is enabled for the repository.
3. Confirm the workflow has read access to Actions runs and logs. It needs no write access to source code.
4. After a failed Android CI run, open its linked `RIDER AutoFix Diagnostics` run and download the `rider-autofix-context-<run-id>` artifact.
5. Give that artifact and the repository to the Browser/Coding Agent with this instruction:

   > Follow `.github/agents/rider-autofix.agent.md` exactly. Diagnose the failed run using the attached diagnostic bundle and the exact failing commit. Fix the actual root cause, preserve all tests, run the required verification, and submit a repair branch/pull request. Do not claim completion without a fresh passing CI run.

## Permissions and safety
The diagnostic workflow requests only `actions: read` and `contents: read`. It does not modify repository files, secrets, branches, pull requests, or releases. The coding agent must use a separate branch and pull request and must not merge automatically.

## Repair loop
1. Android CI completes.
2. Diagnostics workflow collects failing jobs and logs.
3. Coding agent investigates production source and tests.
4. Agent commits the smallest safe repair to a separate branch and opens a PR.
5. PR CI runs the same required checks.
6. Agent reviews the new logs and repeats if necessary.
7. A maintainer reviews and merges only after the complete verification evidence is satisfactory.

## Important limitation
No automated system can guarantee that every possible defect will be fixed. Some failures need unavailable devices, external services, signing credentials, or a human product decision. The system must report those blockers instead of manufacturing a PASS.
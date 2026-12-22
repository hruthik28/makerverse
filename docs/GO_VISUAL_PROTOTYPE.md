# Synthetic prototype visual comparison

The opt-in Playwright suite captures the desktop and narrow dashboards and the three existing studio shells. It uses the local prototype server and a mocked health response. It does not enable Paper execution or contact a target environment.

From `frontend`, run the following in PowerShell.

```powershell
$env:MAKERVERSE_VISUAL_MODE = 'capture'
npx playwright test --config=playwright.visual-prototype.config.ts
$env:MAKERVERSE_VISUAL_MODE = 'compare'
npx playwright test --config=playwright.visual-prototype.config.ts
Remove-Item Env:MAKERVERSE_VISUAL_MODE
```

The commands write local, ignored output under `frontend/test-results/go-visual-baseline` and `frontend/test-results/go-visual-comparison`. Each directory must be absent before its respective run. Preserve any evidence you need before removing these generated directories. The suite refuses to overwrite a previous run. Use the same browser version and host environment for both captures.

Each manifest records the Git commit, a SHA-256 identity of the current `frontend/src` file names and bytes, the browser version, state dimensions and screenshot hashes. Comparison verifies the baseline image hashes and reports exact PNG byte equality for each state. A mismatch is reported in the manifest for review and does not itself fail the capture. Missing, corrupt or incompatible baselines fail the test. The source identity covers `frontend/src` only and does not authenticate the host or establish that the worktree matches the commit.

Results are synthetic observations. The suite leaves `ownerDisposition` as `PENDING` and provides no owner approval, accessibility certification, target evidence or production acceptance. Review screenshots locally before sharing them. No screenshots or manifests need to be committed.

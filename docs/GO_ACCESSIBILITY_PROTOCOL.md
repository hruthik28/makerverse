# Accessibility verification protocol

## Automated checks

Run `npm ci` in `frontend`, then install the Playwright browsers using
`npx playwright install chromium firefox webkit`. Run
`npx playwright test --config=playwright.accessibility.config.ts`.
These checks cover the standalone prototype, keyboard focus, responsive
reflow and reduced-motion preferences. They do not establish authenticated
workflow coverage or full WCAG conformance.

Run the approved disposable browser suite separately for authenticated Book
and Brick workflows. Keep general Paper runtime disabled. Record the exact
commit, browser versions, commands, counts, skips and failure details.

## Manual evidence

An authorized reviewer should record the reviewed commit and build identity,
date, browser and assistive technology versions, device and viewport, steps,
observed results and unresolved issues. Use synthetic accounts and redact
personal data. Review keyboard-only navigation, focus order and restoration,
screen-reader names and announcements, zoom at 200% and 400%, touch targets,
contrast, reduced motion, errors and dialogs. Test physical devices where
required by the acceptance criteria.

Record owner visual disposition separately against the exact reviewed build.
Keep captures and their hashes with the reviewed state and steps. An automated
pass does not supply a manual review or owner approval. Preserve earlier
evidence and record any missing coverage explicitly.

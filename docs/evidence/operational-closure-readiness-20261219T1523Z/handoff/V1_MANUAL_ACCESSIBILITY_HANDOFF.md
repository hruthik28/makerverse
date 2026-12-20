# Manual accessibility evidence handoff

Narrator, NVDA and physical tablet sessions remain unexecuted in this campaign. The [manual protocol](MANUAL_ACCESSIBILITY_PROTOCOL.md) defines scenarios A01–A08. The [blank submission](manual-accessibility-submission.template.json) includes the 55 A and AA success criteria from [WCAG 2.2](https://www.w3.org/TR/WCAG22/). It records no passes.

## Run a session

1. Obtain permission for the isolated environment and synthetic accounts. Record the build, source identity, UTC time, evaluator role, operating system, browser and reader versions, display scale, zoom and input method.
2. Run A01–A07 with Narrator or NVDA. Record the actual spoken output, focus sequence, status announcements and observed behavior. Repeat with the other reader where required by the evaluation scope.
3. Run A08 on a physical tablet. Record model, OS, browser, reader, orientation, touch gestures and observed speech. Test portrait and landscape.
4. Review each applicable WCAG criterion across complete processes and full pages. Record PASS, FAIL, BLOCKED or NOT EXECUTED. For a nonapplicable criterion, record the scope and rationale. Check contrast, text resizing, reflow, keyboard access, focus visibility, target size and status messages explicitly.
5. Attach redacted evidence references and SHA-256 hashes. Record defects and retest results in a new version. Retain speech recordings and consent records only in controlled storage with permission.

## Submit findings

Use the [intake handoff](V1_EXTERNAL_INTAKE_HANDOFF.md) for redacted records. Include tested routes, scenarios, criteria, exceptions, evidence and unresolved issues. Automated axe scans, browser snapshots and emulated touch provide supporting evidence only. A complete manual assessment and appropriate review are necessary before any conformance claim.

# Manual accessibility verification

## Session record

Run only in an authorized local or isolated test environment with synthetic accounts and saved Book and Brick projects. Paper runtime remains disabled. Use Windows Narrator or NVDA with a supported Edge, Chrome or Firefox version. Record the exact Windows, browser, screen-reader and application build versions, source identity, date, evaluator role, display scale, input device and zoom. Record the reader and browser configuration. For tablet work record the physical model, OS, browser, orientation and assistive technology. Obtain permission before recording speech. Use synthetic data and redact recordings before submission.

For each scenario record PASS, FAIL, BLOCKED or NOT EXECUTED, the actual spoken words or observed behavior, reproduction steps, evidence file hashes and defects. PASS requires the expected behavior in the actual session. Record failures and retest after correction. Retain speech logs or recordings in controlled storage and submit redacted excerpts with provenance. Browser accessibility snapshots alone cannot establish speech output.

## Scenarios

| ID | Steps | Expected result and evidence |
| --- | --- | --- |
| A01 | Start the reader, open the local application, navigate headings and landmarks, then sign in with Tab, Shift+Tab and Enter. | Page title, headings, landmark names and input labels are announced. Focus is visible and follows a logical order. Capture the navigation transcript and focus sequence. |
| A02 | Open Projects, create a named Book or Brick project, navigate away and reopen it. Rename and save. | Controls have meaningful names. Creation and save status are announced once and the reopened name is correct. Capture speech and saved revision evidence. |
| A03 | Open the sample dialog from the keyboard. Tab and Shift+Tab through it, dismiss with Escape, then reopen and use its close control. | Dialog name and context are announced, focus stays inside while open and returns to the trigger on close. Record focus and speech for both paths. |
| A04 | In Book calculation enter an invalid precision or dimension and calculate. Correct it and calculate again. | The invalid field and associated error are discoverable and announced. Corrected calculation exposes the results and a status announcement. Capture the error and recovery transcript. |
| A05 | In Brick load a supported demonstration, calculate, inspect results and save. Attempt an empty design and a supported export. | Disabled or invalid states are understandable. Results and save/export status are announced without unexpected focus movement. Record PDF/CSV results and speech. Repeat Book PDF/SVG where available. |
| A06 | Sign out in a second tab while a saved Book export is open. Attempt export, sign in again and reopen. | The failure is announced, the user can recover and the saved revision remains intact. Record alert speech and recovery. |
| A07 | Set native browser zoom to 200% then 400%. Repeat keyboard navigation, dialog, calculation and export. Separately increase supported text size to 200%. | Text and controls remain usable, focus visible, content reflows without loss or unnecessary two-dimensional scrolling. Record actual zoom, viewport, screenshots and speech. |
| A08 | On a physical tablet use touch and the device reader in portrait and landscape. Navigate controls by swipe and explore by touch, then calculate and save. | Targets can be activated, names and states are spoken, reading order remains logical and status changes are announced. Record device details, gestures and observed speech. |

## Exit criteria

Review applicable WCAG 2.2 AA criteria, including relationships, contrast, reflow, keyboard, focus, target size and status messages. Record criterion-level evidence and any exceptions. A failed or unexecuted scenario remains open. This protocol does not grant formal conformance, owner visual approval or release authorization.

# Book calculation examples

These examples use the authenticated, disposable Book workflow under OD-27. Enter the values in Book Studio. Save each configuration to reopen it and export its current revision. Dimensions and margins are in millimetres. The calculations describe the provisional digital model and have no physical binding or print validation. Set thickness to 0.10 mm for both examples.

## Stapled notebook

| Setting | Value |
|---|---|
| Binding | Saddle stitch |
| Printed pages | 16 |
| Signature capacity | 16 |
| Trim width × height | 148 × 210 |
| Sheet width × height | 320 × 230 |
| Top, right, bottom, left margins | 5, 5, 5, 5 |

The result has 1 signature, 4 physical sheets, 8 leaves and no blank slots. The outer sheet has pages 16 and 1 on its front, and 2 and 15 on its back. The candidate spine is 0.8 mm and the cover is 296.8 × 210 mm. Two staples are estimated. The fold marks are at x = 160 mm and y = 80 and 150 mm from the sheet's top-left corner.

Fold each sheet at the center, nest in sheet order, align the staple marks and secure the center fold. Fit the cover using the candidate dimensions. Check the sheet fit before using the layout.

## Sewn journal

| Setting | Value |
|---|---|
| Binding | Pamphlet stitch |
| Printed pages | 36 |
| Signature capacity | 16 |
| Trim width × height | 105 × 148 |
| Sheet width × height | 230 × 168 |
| Top, right, bottom, left margins | 5, 5, 5, 5 |

The result has 3 signatures, 12 physical sheets, 24 leaves and 12 explicit blank slots in the final signature. The candidate spine is 1.8 mm and the cover is 211.8 × 148 mm. The estimated thread length is 1,528.8 mm. The hole marks are at x = 115 mm and y = 47, 84 and 121 mm from the sheet's top-left corner.

Fold and nest each signature. Mark the three positions on the center fold, pierce the folded sheets, sew each signature with thread and finish the thread ends. Fit the candidate cover. The digital estimate does not establish thread strength or a physically verified assembly method.

## Calculation assumptions

The provisional OD-10 and OD-27 model defaults to 0.10 mm stock thickness and uses 80 g/m² stock for mass estimates. Spine width is printed pages divided by two, multiplied by configured stock thickness. Cover width is twice trim width plus the spine. Sheet mass uses full sheet area and stock grammage. The thread estimate per signature is twice trim height plus twice trim width plus twice spine width. These estimates omit handling allowances and physical material behavior. Signature capacity determines the allocated slots, so unused slots are explicitly blank. The requested printed page count stays unchanged.

The PDF has a page for each printed side, a separate cover template and a construction guide. Each SVG ZIP entry contains a physical-size sheet with front shown by default. Open the SVG with `#back` appended to its filename in a browser to display the back. Verify duplex orientation and scale with a test sheet. The cover is a separate trimmed sheet without wrap allowance.

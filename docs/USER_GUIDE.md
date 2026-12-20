# User guide

## Choose a workspace

The default project room contains three sample projects. Open a project by selecting its name. Search by name, filter by studio, or change **Sort by** to find a sample.

![Project room with three sample projects](screens/projects.png)

Select **New project**, enter a name, choose a studio, and select **Create project**. Use **Rename** or **Delete** in the project list to change the current session. Deletion asks for confirmation.

The prototype holds these changes in memory. A refresh or navigation that reloads the app loses them. The workspace **Save unavailable** button is disabled. Creating a prototype project does not create an account project.

## Explore Paper

Open **Folded study / cube** or create a Paper project. Select **Net** or **Model** to switch between two static illustrations. The net uses solid outlines, dashed fold marks, and tab labels as visual examples.

![Sample Paper workspace with a labeled net](screens/paper-prototype.png)

The **Select**, **Move panel**, and zoom controls do not edit geometry. The properties and review panels show sample values. The prototype cannot calculate a new Paper net or export it.

Use the inspector tabs to switch between **Properties**, **Materials**, **Review**, and **Steps**. **Edit sample settings** displays a notice because the prototype does not edit parameters. The workspace navigation also opens the full sample materials, review, and instructions pages.

Paper backend tests cover digital geometry for cubes, cuboids, triangular prisms, and square pyramids. The disposable backend also verifies saving supported configurations. There is no authorized Paper editor or export route in the app. The private PDF and SVG ZIP generators cannot be downloaded through the prototype.

## Calculate a Book

This editor requires a running local service with the approved disposable Book features enabled and an authenticated account. It is separate from the sample workspace. Open **Account**, sign in, and select **Calculate a Book**. If account status is unavailable, check the local service.

1. Select **A5 saddle notebook** or **A6 sewn booklet** to load a demonstration. You can also enter the fields directly.
2. Choose **Binding**, **Printed pages**, and **Signature capacity**. Both counts use multiples of four from 8 to 64.
3. Enter trim and sheet dimensions in millimetres. Select A5 or A6 for the trim size, or enter custom dimensions.
4. Enter **Paper thickness** and all four sheet margins. Thickness ranges from 0.01 to 2.00 mm. A margin of zero is allowed.
5. Select **Calculate Book**. After the first calculation, edits request an updated result automatically.
6. Review **Fits this sheet** or **Does not fit this sheet**. Expand a signature and sheet to inspect its front and back. Blank slots remain blank.

The results include sheet and signature counts, binding marks, a cover layout, and provisional material estimates. A cover is a separate trimmed sheet without wrap allowance.

The following image shows the sample workspace. The authenticated calculation editor is separate.

![Sample Book workspace with page positions](screens/book-prototype.png)

## Save and export a Book

1. After calculation, select **Save Book project**. Record the project ID and revision number.
2. Select **Download PDF** or **Download SVG ZIP** for the current saved, fitting revision. The PDF includes sheet sides, cover, estimates, and numbered instructions.
3. After editing, calculate and select **Save new revision** before downloading again.
4. To reopen, select **List saved Books** and choose a result. Select **Reopen Book**. You can also enter a project ID and revision number.

Historical revisions are read only for saving. If a save outcome is unknown, use **Check save outcome** when offered. If another revision exists, reopen the current revision before saving. A non-fitting layout cannot be exported.

Check duplex orientation and print scale with a test sheet. Use actual size when printing. In an SVG ZIP, a body sheet shows its front by default. Append `#back` to the filename in a browser that supports SVG fragment targeting to view the back.

## Calculate a Brick design

The authenticated local editor requires the disposable Brick features. Open **Account**, sign in, and select **Calculate a Brick design**.

1. Select **Load House demo**, **Load Bridge demo**, or **Load Tower demo**. Select **Start empty design** to start with no placements.
2. Search the component catalogue by ID. Select **Add placement** to add a part.
3. Choose the part, color, and supported rotation. Enter integer X, Y, and Z grid coordinates. Z identifies the layer.
4. Use **Remove placement** to remove a part. Enter optional inventory quantities. Leave a quantity blank if you do not know it.
5. Select **Calculate Brick design**. Review the digital preview, findings, inventory, and placement stages.

The catalogue contains synthetic `unit` and `plate2` parts. A shared face of positive area connects matching connection classes. Edge and corner contact do not connect parts. Overlapping bounds on all three axes indicate a collision.

The sample workspace below is decorative. Use the authenticated editor for digital placements.

![Sample Brick workspace with a decorative structure](screens/brick-prototype.png)

## Save and export a Brick design

1. Select **Save as Brick project** after calculation. Record the project ID and revision number.
2. For a ready saved revision, select **Download parts CSV** or **Download stage PDF**.
3. After edits, calculate again and select **Save new revision**. Unsaved edits cannot be exported.
4. To reopen, enter the **Brick project ID** and **Revision number**, then select **Reopen saved revision**.

The CSV distinguishes unknown inventory from zero. The PDF contains digital stages and a parts list. Collisions or disconnected geometry block complete instructions and exports. A shortage alone does not block geometry.

## Read findings

- A blocked result means the current design cannot produce a complete export. Correct the reported input or placement and calculate again.
- A Book fit result describes the digital sheet bounds. Increase sheet dimensions or reduce trim dimensions or margins if the layout does not fit.
- A Brick finding identifies affected placements. Check their coordinates and rotations, then calculate again.
- A prototype review is illustrative. Its count and warnings do not represent a calculation.

Digital results do not establish physical fit, print accuracy, binding strength, connector compatibility, or structural safety.

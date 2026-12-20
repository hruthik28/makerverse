# Book Studio

OD-27 authorizes the local/disposable Book workflow. See [owner decisions](OWNER_DECISIONS.md) for the scope and [examples](BOOK_CALCULATION_EXAMPLES.md) for reproducible configurations. The editor supports A5 and A6 trim selections and direct custom trim dimensions. Sheet dimensions and all four margins are entered explicitly.

## Calculation model

- Printed pages range from 8 to 64 in multiples of four. A leaf has two pages and a folded sheet has two leaves. Signature capacity is also a multiple of four from 8 to 64.
- Allocate full signature capacity to each signature. The final signature can contain explicit blank slots. Printed page numbers are never added or removed.
- For a signature starting at page `a` and ending at allocated page `b`, number sheets from `i = 0`. The front slots are `b - 2i, a + 2i`. The back slots are `a + 2i + 1, b - 2i - 1`. Numbers beyond the printed count are blank. Sheets are centered on the explicit sheet dimensions. Margins determine fit.
- Saddle stitch uses two staple positions at one-third and two-thirds of trim height. Pamphlet stitch uses holes at one-quarter, one-half and three-quarters. Coordinates use a top-left origin in millimetres. The rational offsets remain explicit.
- Configured leaf thickness ranges from 0.01 to 2.00 mm with at most two decimal places. Its default is 0.10 mm. Spine width is printed pages divided by two, multiplied by thickness. Cover width is twice trim width plus spine width. Cover height equals trim height.
- The provisional stock mass estimate uses 80 g/m² and full sheet area. Cover mass uses cover area. Thread length per signature is twice trim height plus twice trim width plus twice spine width. Staple count is two per signature for saddle stitch. These estimates exclude waste, adhesive, handling and physical material behavior.

The two bindings have separate marks, materials and instructions. The cover is a separate trimmed sheet with no wrap allowance. Verify printer duplex orientation and scale with a test sheet. These calculations do not establish physical print scale, stock suitability, binding strength or professional manufacturing accuracy.

## Construction exports

The PDF contains each sheet side at the stated physical size, the cover template, material estimates and numbered instructions. SVG ZIP contains one SVG per physical body sheet and one for the separate cover. Each body SVG shows the front by default. Open the SVG with `#back` appended to the filename to show the back in a browser supporting SVG fragment targeting. The manifest records physical sheet dimensions and safe revision-based filenames. Check printer settings and use actual size.

Millimetre geometry uses exact decimal values. Rational mark offsets are preserved in SVG viewports. PDF requires conversion to points, for which the digital writer uses decimal128 arithmetic. The output makes no physical precision guarantee. Non-fitting layouts cannot be exported.

## Local API and persistence

The disposable profile requires explicit Book calculation, persistence and export flags. The editor calculates through `POST /api/v1/book/calculations`. Book creation uses `POST /api/v1/book/saved-configurations` with an operation ID. A revision uses `POST /api/v1/book/saved-configurations/{projectId}/revisions` with a request ID and expected version. Both require the mutation deadline header and existing authenticated same-origin CSRF protection. Reopen uses `GET /api/v1/book/saved-configurations/{projectId}/revisions/{version}`.

The shared project export route `POST /api/v1/projects/{projectId}/exports` accepts the current revision ID and format `PDF` or `SVG`. Book revisions use the shared project identity and immutable revision tables. The Book subtype stores a canonical snapshot with its derivation version and SHA-256 integrity check. Fenced mutation receipts protect replay and optimistic concurrency. A failed or uncertain save retains its original operation identity for checking the outcome.

V19 adds the Book subtype. Book-specific export evaluation covers 450 binding/page/capacity combinations and dimension boundaries. The disposable exporter limits output to 8 MiB and admits two concurrent Book exports. These local limits do not establish production capacity.

## Verification and limits

The synthetic export workload exercises both bindings, every supported page count and capacity, and minimum and maximum dimension cases. Local measurements support bounded disposable evaluation only. They do not establish production memory, concurrency or throughput limits. Saved revisions are owner-scoped and exports use the current saved head. Production activation and deployment remain outside OD-27.

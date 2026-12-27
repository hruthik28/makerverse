# Book and Brick release scope

The designated existing Render service is the production target for this release. Book and Brick are in scope. Paper creation and activation remain disabled. Paper provenance and activation remain a separate workstream. Shared assistance and shared workflows are outside this release.

The read-only `ops/go-campaign/book_brick_scope.py` projection records this scope alongside each original evaluator disposition. It never changes the governing evaluator, marks a deferred gate passed, grants release authority, or authorizes deployment. The original release gate and all applicable security, persistence, operational and recovery requirements remain in force. The output is advisory and cannot substitute for a source-bound authorization or target evidence.

From a clean checkout, run `python -B ops/go-campaign/book_brick_scope.py --output <new-report-file>` with a new output path outside the checkout. The tool refuses dirty checkouts and existing output files. Run `python -B -m unittest discover -s ops/go-campaign -p test_book_brick_scope.py` for focused tests.

Production remains NO_GO until the applicable evidence and release authorization requirements are genuinely met. A scope decision does not establish database binding, backup recoverability, target capacity, monitoring or rollback readiness.

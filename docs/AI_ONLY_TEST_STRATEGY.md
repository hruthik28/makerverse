# AI-only verification strategy

Use the [canonical regression](V1_ACCEPTANCE_AUTOMATION.md) for current-source local evidence. It covers PostgreSQL, migration validation, live Playwright, frontend units and build, operational failure probes, export workloads, visual captures and cleanup. Retain source and automation identities and verify the sealed manifest.

Run the model tests with `python -B -m unittest discover -s ops/ai-only -p 'test_*.py'`. Seal an assessment with `python -B ops/ai-only/assess.py seal --canonical-manifest <repository-relative-manifest> --canonical-sha256 <independently-retained-digest>`. Verify the resulting package with `python -B ops/ai-only/assess.py verify <package> --sha256 <retained-digest>`.

The evaluator checks the canonical package before assessing the revised criteria. Automated visual checks cover recorded states, keyboard focus, zoom, responsive layouts and axe rules. They do not establish a manual screen-reader experience, physical-device performance or WCAG certification. Security and recovery tests on disposable infrastructure retain their local scope. Target evidence and explicit production decisions remain separate.

The earlier [intake and follow-up process](closure/V1_CURRENT_BASELINE_OPERATIONS.md) remains available for historical evidence verification. The AI-only model has no communication tracking, external acknowledgements, reminders or escalation prerequisites.

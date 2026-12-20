# Disposable studio feasibility prototypes

This Java 21/Maven reactor is isolated under `feasibility/` and has no production application, Spring, database, persistence, authentication, frontend, API, or deployment dependency. It is authorized only for software-only T08/T09/T10 feasibility probes under the owner decision dated 2026-12-06. It does not authorize physical work, participants, Phase 7, OR-08, production integration, or release.

Candidate features are intentionally bounded: Paper uses a fixed spanning-tree net, convex polygon overlap checks and candidate tab dimensions; Book uses a candidate end-padding blank convention (`0`) and candidate signature capacity; Brick uses a synthetic catalogue, axis-aligned grid bounds and candidate same-class touch connectivity. PDFs are deterministic comparison diagrams, not approved production or print-ready exports. See [the run record](../docs/FEASIBILITY_RESULTS.md) for exact coverage, hashes and limitations.

Run modules in priority order from the repository root. Each module's expected-reference comparison remains blocked until separate, qualified reference authoring and checking is complete:

```powershell
mvn -f feasibility/pom.xml -pl t08-paper test
mvn -f feasibility/pom.xml -pl t08-paper package
java -cp feasibility/t08-paper/target/classes com.makerverse.feasibility.paper.PaperCli feasibility/fixtures/t08-paper-cases.csv feasibility/evidence/T08
mvn -f feasibility/pom.xml -pl t09-book test
java -cp feasibility/t09-book/target/classes com.makerverse.feasibility.book.BookCli feasibility/fixtures/t09-book-cases.csv feasibility/evidence/T09
mvn -f feasibility/pom.xml -pl t10-brick test
java -cp feasibility/t10-brick/target/classes com.makerverse.feasibility.brick.BrickCli feasibility/fixtures/t10-brick-catalogue.csv feasibility/fixtures/t10-brick-cases.csv feasibility/evidence/T10
```

Run the analogous T09 and T10 module commands only after reviewing the preceding prototype's test and artifact evidence. JUnit checks establish local invariants and deterministic generation only. Each CLI marks independent reference comparison `BLOCKED` until separately authored expected values have been qualified, reviewed, frozen, and hashed.

Fixtures use explicit candidate values for reproducibility. They do not approve product dimensions, materials, tolerances, binding profiles, catalogue content, grid rules, or production limits. Generated evidence under `feasibility/evidence/` is experimental and must never be substituted for independent expected output.

Current test/artifact disposition and limitations: [`docs/FEASIBILITY_RESULTS.md`](../docs/FEASIBILITY_RESULTS.md).

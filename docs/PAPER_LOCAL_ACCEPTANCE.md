# Paper local acceptance evidence

## Multi-copy SVG manifest correction — 2026-12-28

The private multi-copy SVG ZIP now includes the same `formatVersion` and `studio`
identity fields as the single-copy manifest. A regression checks deterministic
output, all three sheet entries and their manifest references. The focused Paper
geometry, export, canonicalization and save-contract suite passed 51/51 before
this change. The SVG export suite passed 4/4 after it. This verifies the pure
exporter locally. Ordinary Paper runtime activation remains subject to OD-PAPER-05.

## Paper domain gaps — 2026-12-18

Private PDF/SVG panel labels and single-sheet material estimates are implemented. The sanctioned regression passed 283 backend and 18 Playwright tests. The focused suite passed 37 tests. OD-PAPER-05 remains NOT SATISFIED. See the [completion report](PAPER_COMPLETION_REPORT.md) and [evidence manifest](evidence/paper-domain-gaps-20261218/manifest.json).

## Final Paper evidence verification — 2026-12-18

The earlier 279-test run excluded the final demo test. The complete rerun passed 280/280 backend, 18/18 Playwright, 22/22 Paper persistence and 10/10 Paper HTTP tests. The focused suite passed 58/58, frontend units passed 13/13 and the build passed. The final demo test is included in the rerun. OD-PAPER-05 remains NOT SATISFIED. See the [report](PAPER_COMPLETION_REPORT.md) and [hash manifest](evidence/paper-final-20261218/manifest.json).

## Paper campaign — 2026-12-18

Paper campaign, 2026-12-18. Save-layout projection now delegates to the authoritative Paper net generator. Tab and bounds tampering are rejected. Four named configuration fixtures pass save and fit checks. See [completion report](PAPER_COMPLETION_REPORT.md).

## Latest integrity verification — 2026-12-18

The sanctioned regression passed 277/277 backend and 18/18 Playwright tests. The focused geometry, derivation, layout and export run passed 27/27. V1–V18, upgrade/rollback and repeat migration passed, with 9/9 disposable cleanup. The criterion crosswalk below identifies the supporting methods. General Paper activation remains unauthorized.

## Independent criterion crosswalk — 2026-12-18

The implementation is confined to the four approved families. The following tests exercise the listed behavior; each name is a test method in the named class under `backend/src/test/java`.

| Criterion | Implementation | Behavioral evidence |
|---|---|---|
| Solid dimensions and topology | PaperSolidGenerator | PaperSolidGeneratorTest.cubeUsesStableIndexedTopologyAndAnalyticalMeasurements, cuboidUsesIndependentDimensionsAndSixFaces, triangularPrismUsesStrictSideLengthsAndAnalyticalHeronArea, squarePyramidHasCenteredApexAndCorrectSlantFaceArea |
| Invalid and repeatable geometry | PaperSolidGenerator | PaperSolidGeneratorTest.malformedGeometryIsRejectedWithoutChangingApprovedFamilySet, repeatedIrrationalTriangleAssessmentIsDeterministicAndImmutable |
| Net topology and asymmetric orientation | PaperNetGenerator | PaperNetGeneratorTest.cuboidUsesApprovedCrossTreeAndSevenFixedTabs, cubeUsesSameTopologyWithEqualDimensions, triangularPrismUsesGeneralTriangleStripAndOppositeEndFaces, asymmetricTriangleUsesSameCanonicalSideOrientationAsTheSolid, squarePyramidUsesCenteredSquareAndFourLateralFaces |
| Fixed tabs, overlap and bounds | PaperNetGenerator | PaperNetGeneratorTest.tabsExtendEightMillimetresAndTaperByTenPercentAtBothEnds, everyFamilyUsesTheApprovedTabSeamAssignmentsAndTabInclusiveBounds, everyFamilyKeepsGeneratedTabsClearOfOtherFacesAndTabs, geometricallyValidTriangleWithOverlappingFixedTabsIsRejectedAsInvalidNet |
| Markings and instructions | PaperNetMarkings, PaperAssemblyInstructions | PaperNetMarkingsTest.foldMarksExactlyFollowApprovedFoldEdgesAndCutsAreUnionBoundary, rejectsDegenerateFacePolygons; PaperAssemblyInstructionsTest.mapsEachApprovedFoldToOneOrderedInstructionAndBothFaceIds, producesDeterministicImmutableInstructionsAcrossAllFamilies, rejectsFoldReferencesOutsideTheNet |
| Measurements | PaperNetMeasurements | PaperNetMeasurementsTest.cubeReportsAnalyticalCutAreaAndTabInclusiveExtents, allSupportedFamiliesProduceStablePositiveMeasurements, rejectsNullAndDegenerateFaceGeometry |
| Fit and invalid layouts | PaperSheetLayout, PaperDesignDerivation | PaperSheetLayoutTest.everyApprovedFamilyFitsItsExactTabInclusiveBoundaryDeterministically, justOutsideBoundaryDoesNotFitAndWholeNetQuarterTurnCanFit, zeroPrintableAreaIsInvalidAndMalformedDimensionsAreRejected, malformedDisconnectedNetIsRejectedInsteadOfClassifiedAsFit; PaperDesignDerivationTest.assessesOneDerivedDesignAgainstSheetAndPreservesValidNonfitDesign |
| Deterministic artifacts | PaperPdfExport, PaperSvgZipExport | PaperPdfExportTest.createsDeterministicPrintScaleVectorPdfForEachApprovedFamily, usesLandscapePhysicalPageAndRejectsBlockedOrMismatchedAssessment; PaperSvgZipExportTest.createsDeterministicContractNamedZipForEachApprovedFamily, rejectsBlockedLayoutsAndMismatchedAssessmentInsteadOfProducingAnArtifact |
| Input and canonicalization | PaperSaveContract, PaperCanonicalizer | PaperSaveContractTest.acceptsEachApprovedFamilyAndCustomStockSheetShape, rejectsInvalidBoundsPrecisionTokensTriangleAndUnknownKeys, validNonfittingGeometryRemainsSaveableAndReturnsBlockingFinding; PaperCanonicalizerTest.reproducesEveryApprovedPaperEnvelopeVector; PaperRawInputFingerprintTest.paperPreviewVectorsProduceTheirApprovedCanonicalBytesAndDigests, paperRawInputRejectionsReachSaveValidationOrCanonicalization |
| Persistence and recovery | PaperProjectPersistence | PaperProjectPersistencePostgresIntegrationTest.createIsAtomicOwnerScopedCanonicalAndIdempotentlyReconcilable, saveAppendsExactCanonicalRevisionAndReplaysBeforeExpectedVersion, subtypeWriteFailureRollsBackRevisionAndHead, receiptWriteFailureRollsBackRevisionHeadAndSubtypeAndClosesAttempt, committedSaveWithLostCommitAcknowledgementReconcilesAndReplaysExactly, distinctConcurrentSavesAgainstOneHeadAppendExactlyOneRevision |
| Disposable HTTP boundary | PaperProjectController | PaperProjectControllerFeatureFlagTest.routeRequiresDisposableProfileAndExplicitPaperFlag; PaperProjectHttpPostgresIntegrationTest.ownerIsolationAndCsrfOriginSessionControlsApplyToPaperMutations, generatedFacesPanelsAndUnknownSaveFieldsAreRejected |

Run from `backend` with `mvn -B "-Dtest=PaperNetGeneratorTest,PaperDesignDerivationTest,PaperSheetLayoutTest,PaperPdfExportTest,PaperSvgZipExportTest" test` for the focused geometry increment. The PostgreSQL and HTTP classes require the sanctioned `.\frontend\scripts\test-e2e.ps1` runner from the repository root. The tab intersection assertions use Java2D Area and computed double coordinates. They cover representative configurations and two distinct rejection paths, with no guarantee of exact classification for arbitrarily close intersections or all irrational boundaries. No physical validation or general runtime activation follows.
## Gates-exhaustion campaign — 2026-12-18

Generated fixed-tab overlaps now raise the domain validation exception consistently. A triangular-prism regression exercises the overlapping case and a valid comparison. The focused Paper net, derivation, layout and export suites passed 26/26 on the host. The final sanctioned run passed 276/276 backend and 18/18 browser tests, with V1–V18 migration validation and 9/9 cleanup. This is local software evidence. OD-PAPER-05 remains NOT SATISFIED and general activation remains unauthorized.

This crosswalk records the local software evidence for OD-PAPER-05. It uses the 2026-12-18 sanctioned regression as the last recorded full baseline before the current campaign. The current campaign's verification results must be recorded separately. OD-PAPER-05 remains NOT SATISFIED pending formal disposition and separate activation authorization. Paper HTTP is limited to the disposable profile and explicit default-false flag.

| Condition | Local evidence | Disposition and limits |
|---|---|---|
| Paper subtype and relational constraints | V6–V18 migrations, CoreSchemaPostgresIntegrationTest, PostgresMigrationUpgradeIntegrationTest | Verified in disposable PostgreSQL. Production provisioning remains fenced. |
| Canonical bytes and fingerprints | PaperCanonicalizerTest.reproducesEveryApprovedPaperEnvelopeVector, encodesTheApprovedEmptyInitialDraftWithoutDefaults | Verified locally against approved canonical vectors and exact empty draft. |
| Protected raw input vectors | PaperRawInputFingerprintTest.paperPreviewVectorsProduceTheirApprovedCanonicalBytesAndDigests, paperRawInputRejectionsReachSaveValidationOrCanonicalization | Verified by exercising canonicalization and validation with protected fixture inputs. |
| Input bounds and resources | PaperSaveContractTest.acceptsEachApprovedFamilyAndCustomStockSheetShape, rejectsInvalidBoundsPrecisionTokensTriangleAndUnknownKeys; PaperProjectPersistencePostgresIntegrationTest.savesAllApprovedFamiliesAndProfilePairsAndRoundTripsCustomMaterialAndMargins, unavailableApprovedProfileVersionIsRejectedWithoutAppendingARevision | Local validation and persistence roundtrip. Unknown profile versions fail closed. |
| Geometry and topology | PaperSolidGeneratorTest, PaperNetGeneratorTest.geometricallyValidTriangleWithOverlappingFixedTabsIsRejectedAsInvalidNet, PaperNetMarkingsTest, PaperNetMeasurementsTest, PaperAssemblyInstructionsTest | Analytical and deterministic cases for the four approved families, fixed tabs, folds, labels and instruction references. Overlapping generated tabs are rejected without changing the fixed tab geometry. No arbitrary surface unfolding or physical validation is claimed. |
| Fit and validation | PaperSheetLayoutTest, PaperDesignDerivationTest, PaperSaveContractTest.validNonfittingGeometryRemainsSaveableAndReturnsBlockingFinding | Inclusive computed-coordinate boundaries, orientation, zero printable area and nonfit findings. IEEE-754 double geometry does not guarantee mathematical exactness for all irrational boundaries or arbitrarily close intersections. No fit epsilon. |
| Export | PaperPdfExportTest, PaperSvgZipExportTest | Deterministic pure single-sheet artifacts and blocked/mismatched assessment rejection. No Paper export HTTP route or UI is authorized. |
| Atomic persistence and ownership | PaperProjectPersistencePostgresIntegrationTest.createIsAtomicOwnerScopedCanonicalAndIdempotentlyReconcilable, saveAppendsExactCanonicalRevisionAndReplaysBeforeExpectedVersion, subtypeWriteFailureRollsBackRevisionAndHead, receiptWriteFailureRollsBackRevisionHeadAndSubtypeAndClosesAttempt | Verified in disposable PostgreSQL, including append-only history and rollback. |
| Recovery and concurrency | PaperProjectPersistencePostgresIntegrationTest.interruptedSaveAdmissionReconcilesToConfirmedNoncommit, committedSaveWithLostCommitAcknowledgementReconcilesAndReplaysExactly, distinctConcurrentSavesAgainstOneHeadAppendExactlyOneRevision | Existing private mutation protocol is exercised without a public recovery route. |
| HTTP security | PaperProjectHttpPostgresIntegrationTest (10 cases), PaperProjectControllerFeatureFlagTest.routeRequiresDisposableProfileAndExplicitPaperFlag, paper-disposable-api.spec.ts | Disposable-only authenticated CREATE/SAVE, ownership masking, CSRF/Origin/session, rate limit, validation, replay and conflict. Both profile and flag required. No ordinary runtime or Paper UI. |
| Resource usage | PaperLocalWorkloadTest.repeatedDigitalDerivationAndExportsRemainDeterministic, maximumDimensionsRemainValidButDoNotFitOrdinarySheet | Synthetic local byte/time observations and boundary checks only. OD-07 candidates remain unapproved; target memory, throughput and concurrency capacity are unverified. |
| Activation and release | OD-PAPER-05 and explicit disposable integration authorization | Separate owner activation disposition required. OR-05 and OR-08 remain OPEN, production clock FENCED, production deployment/release unauthorized. |

The full baseline recorded 264/264 backend and 15/15 Playwright tests, PostgreSQL 17.12, V1–V18 migration validation, upgrade/rollback and repeat checks, and 8/8 disposable resource cleanup. These are local software checks. They do not establish physical suitability, production capacity, independent security assurance or release approval.

## Final local campaign — 2026-12-18

The final sanctioned regression passed 274/274 backend and 18/18 Playwright tests, with V1–V18 migration validation, upgrade/rollback and repeat checks, and 9/9 cleanup. Paper HTTP PostgreSQL tests passed 10/10 and private persistence tests 22/22. This is local software evidence. The [WP14 local manifest](evidence/wp14-20261218-local/manifest.json) records remaining blocked criteria. OD-PAPER-05 remains NOT SATISFIED and general runtime activation remains unauthorized.

The subsequent focused host run passed 26/26 Paper net, derivation, layout and export tests, including rejection of overlapping fixed tabs. The full regression above predates this focused increment.




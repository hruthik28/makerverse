# Maven host skip inventory

Snapshot from Surefire XML for the PR remediation worktree. The host has no test database. The disposable CI job supplies the required services and runs these cases in clock-aware stages. Unit tests cover portions of the same domains, and the integration cases retain their own assertions.

Each method below is a separate skipped test. The reason is the first unmet JUnit environment condition reported by Surefire.

## com.makerverse.platform.book.BookCalculationPostgresHttpIntegrationTest

Book calculation unit tests cover geometry and fit; HTTP authentication requires PostgreSQL.

JUnit condition reported: Environment variable [MAKERVERSE_TEST_DISPOSABLE_DATABASES] does not exist.

- `authenticatedCalculationCoversBothBindingsEverySupportedTupleAndFitOutcomes`
- `calculationRequiresAuthenticatedSession`
- `invalidDimensionReturnsFieldAddressedValidationWithoutEchoingInput`

## com.makerverse.platform.book.BookSavedWorkflowPostgresHttpIntegrationTest

Book export unit tests cover generated files; save, reopen and export require PostgreSQL.

JUnit condition reported: Environment variable [MAKERVERSE_TEST_DISPOSABLE_DATABASES] does not exist.

- `bothBindingsSaveReopenAndExportOnlyCurrentOwnedFittingRevision`

## com.makerverse.platform.brick.BrickCalculationPostgresHttpIntegrationTest

Brick analyzer unit tests cover calculations; HTTP and persistence require PostgreSQL.

JUnit condition reported: Environment variable [MAKERVERSE_TEST_DISPOSABLE_DATABASES] does not exist.

- `authenticatedCalculationReturnsDerivedStagesAndDoesNotPersistProjects`
- `blockedDraftReopensAndCanBeCorrectedWithInventoryAndRotation`
- `brickRevisionHistoryFailsClosedWhenStoredRevisionIntegrityIsTampered`
- `brickRevisionHistoryMasksForeignAndMissingProjectsAndRejectsClientOwnerInput`
- `brickRevisionHistoryRequiresLiveSessionAndUnsafeBrickMutationStillRequiresCsrfAndOrigin`
- `brickRevisionHistoryReturnsOrderedIntegrityCheckedMetadataOnly`
- `calculationsRequireAuthenticatedSession`
- `catalogueIsAuthenticatedAndMatchesTheCalculationRelease`
- `corruptSavedSnapshotReturnsProblemWithoutDownloadHeaders`
- `csvAndPdfExportsUseAuthenticatedTransientCalculation`
- `explicitSaveCreatesOwnerScopedRevisionAndReopensExactCatalogueRelease`
- `explicitlySelectedHistoricalRevisionReadsExactSnapshotWithoutMutationOrCurrentFallback`
- `invalidRotationReturnsFieldErrorAndCollisionReturnsValidationFindings`
- `savedRevisionConflictIsOptimisticAndUnavailableOrCorruptCatalogueFailsClosed`
- `savedRevisionExportRequiresExactCurrentRevisionAndIsReadOnlyAndOwnerScoped`

## com.makerverse.platform.persistence.CoreSchemaPostgresIntegrationTest

Schema and privilege checks require real PostgreSQL.

JUnit condition reported: Environment variable [MAKERVERSE_TEST_DATABASE_URL] does not exist.

- `migratedCoreSchemaIsAvailableToRestrictedRuntimeRole`

## com.makerverse.platform.persistence.DatabaseClockWatermarkPostgresIntegrationTest

Clock fencing and ordering require a migrated PostgreSQL database.

JUnit condition reported: Environment variable [MAKERVERSE_TEST_DATABASE_URL] does not exist.

- `clockWatermarkControlIsDurableAndProvisioningFenced`
- `disposableProvisioningSerializesIssuanceAndKeepsWatermarkAcrossBusinessRollback`
- `fencedLineageNeverRunsBusinessWork`

## com.makerverse.platform.persistence.PostgresMigrationUpgradeIntegrationTest

Creates isolated databases to exercise successful and failed Flyway upgrades.

JUnit condition reported: Environment variable [MAKERVERSE_TEST_ADMIN_URL] does not exist.

- `supportedV1DataSurvivesUpgradeAndInconsistentLegacyRowsFailClosed`

## com.makerverse.platform.projects.CursorProjectListingPostgresIntegrationTest

Cursor ordering and ownership require a provisioned database clock and HTTP context.

JUnit condition reported: Environment variable [MAKERVERSE_TEST_DISPOSABLE_DATABASES] does not exist.

- `appliesStudioAndLiteralSubstringFiltersBeforePagination`
- `createsOwnerScopedMetadataOnlyShellAndExactRetryReplaysWithoutStudioRows`
- `csrfAndOriginAreRequiredAndRepeatedOperationInParallelCreatesOnlyOneShell`
- `expiredSessionCannotReadOwnerListing`
- `listingDoesNotRequireCsrfButExistingUnsafeRoutesStillEnforceOriginAndCsrf`
- `pagesAreStableOwnerScopedAndContinueWithoutDuplicateRows`
- `projectDetailDoesNotRequireCsrfAndOriginDoesNotChangeReadAuthorization`
- `projectDetailIsOwnerScopedAndReturnsOnlyMetadataAndLifecycleState`
- `projectDetailRequiresLiveSessionAndRejectsClientOwnerParameters`
- `projectRenameDatabaseFailureRollsBackMetadata`
- `projectRenameIsOwnerScopedOptimisticAndMetadataOnly`
- `projectRenameUsesTheExistingPersistentIdentityRateLimit`
- `rejectsForeignOwnerAndChangedQuerySortOrLimitCursorReuse`
- `rejectsMalformedDuplicateAndOutOfRangeParametersAndRequiresAuthentication`
- `rejectsOwnerSpoofingInvalidFieldsChangedReplayAndMissingAuthentication`

## com.makerverse.platform.projects.PaperProjectHttpPostgresIntegrationTest

HTTP ownership, revisions and exports require a provisioned database clock.

JUnit condition reported: Environment variable [MAKERVERSE_TEST_DISPOSABLE_DATABASES] does not exist.

- `competingHttpSavesAgainstOneHeadHaveOneWinnerAndOneConflict`
- `concurrentExactCreateDeliveryProducesOneProjectAndOneRevision`
- `createRejectsOwnerFieldsUnknownFieldsOtherStudiosAndInvalidNames`
- `createReplayIsCompactAndChangedPayloadConflictsWithoutAnotherRevision`
- `createReusesProjectShellNameNormalizationAndCodePointBoundary`
- `generatedFacesPanelsAndUnknownSaveFieldsAreRejected`
- `ownerIsolationAndCsrfOriginSessionControlsApplyToPaperMutations`
- `paperCreateIsAuthenticatedOwnerScopedAndReturnsExactEmptyInitialDraft`
- `saveAppendsImmutableRevisionAndExactReplayPrecedesExpectedVersionCheck`
- `saveChangedPayloadAndStaleVersionAreRejectedWithoutHeadAdvance`

## com.makerverse.platform.projects.PaperProjectPersistencePostgresIntegrationTest

Persistence, ownership and revision behavior require PostgreSQL.

JUnit condition reported: Environment variable [MAKERVERSE_TEST_DISPOSABLE_DATABASES] does not exist.

- `committedSaveWithLostCommitAcknowledgementReconcilesAndReplaysExactly`
- `concurrentRenamesAgainstOneMetadataVersionHaveOneWinner`
- `concurrentRevisionCleanupCallsConvergeWithoutPruningCurrentRevision`
- `confirmedProjectDeletionIsOwnerScopedAndRetiresReceiptsAtomically`
- `countCapKeepsBelowLimitProjectsAndPrunesOldestRowsInBoundedBatches`
- `createIsAtomicOwnerScopedCanonicalAndIdempotentlyReconcilable`
- `distinctConcurrentSavesAgainstOneHeadAppendExactlyOneRevision`
- `expiredDeletionReceiptsAreRemovedInBoundedBatchesOnly`
- `expiredNonCurrentRevisionsAreRemovedAtTheExactAgeInBoundedRepeatableBatches`
- `interruptedSaveAdmissionReconcilesToConfirmedNoncommit`
- `liveReplayReceiptsAllowTemporaryOverflowThenExpireIntoBoundedReclamation`
- `ownerScopedRenameChangesMetadataOnlyAndPreservesSubmittedName`
- `privateCopyCreatesIndependentDraftAndConcurrentExactReplayUsesOneAtomicResult`
- `privateCopyReceiptFailureRollsBackDestinationAndInterruptedAdmissionClosesWithoutRetry`
- `receiptWriteFailureRollsBackRevisionHeadAndSubtypeAndClosesAttempt`
- `renameMasksForeignProjectsAndRejectsStaleMetadataVersion`
- `retainedHistoricalRevisionReadIsExactOwnerScopedAndDoesNotExposeAbsentRows`
- `saveAppendsExactCanonicalRevisionAndReplaysBeforeExpectedVersion`
- `savePrunesOldestRevisionAtomicallyAndKeepsItsLiveReplayAvailable`
- `savesAllApprovedFamiliesAndProfilePairsAndRoundTripsCustomMaterialAndMargins`
- `subtypeWriteFailureRollsBackRevisionAndHead`
- `unavailableApprovedProfileVersionIsRejectedWithoutAppendingARevision`

## com.makerverse.platform.security.AuthSessionPostgresHttpIntegrationTest

Real session and account lifecycle requires PostgreSQL; security unit tests cover boundaries only.

JUnit condition reported: Environment variable [MAKERVERSE_TEST_DATABASE_URL] does not exist.

- `concurrentResetTokenRedemptionHasExactlyOneWinner`
- `csrfBootstrapLoginSessionRestoreAndLogoutUsePostgresqlState`
- `registrationVerificationPasswordChangeAndResetPersistAtomically`
- `resetRequestAcknowledgementDoesNotRevealWhetherAccountExists`
- `wrongPasswordAndUnknownIdentityHaveEquivalentAuthenticationFailures`

## com.makerverse.platform.security.CursorNoncePostgresIntegrationTest

Nonce persistence and replay constraints require PostgreSQL.

JUnit condition reported: Environment variable [MAKERVERSE_TEST_DATABASE_URL] does not exist.

- `allocationIsNotReusedAfterCallerRollbackAndRuntimePrivilegesAreNarrow`
- `nonceAllocationIsUniqueAcrossConcurrentProviderInstances`

## com.makerverse.platform.security.EmailOutboxMailpitPostgresIntegrationTest

Delivery requires PostgreSQL and disposable Mailpit.

JUnit condition reported: Environment variable [MAKERVERSE_TEST_DATABASE_URL] does not exist.

- `transientSmtpFailureRetriesOnceThenDeliversWithoutDuplicateMessage`
- `verificationAndPasswordResetMessagesAreDispatchedAndSecretsErased`

## com.makerverse.platform.security.EncryptionKeyRotationPostgresIntegrationTest

Stored ciphertext rotation requires PostgreSQL.

JUnit condition reported: Environment variable [MAKERVERSE_TEST_DISPOSABLE_DATABASES] does not exist.

- `persistedCsrfAndOutboxCiphertextSurvivesContextRestartAndRejectsMissingRetainedKeys`

## com.makerverse.platform.security.IdentityRetentionPostgresIntegrationTest

Retention and deletion require PostgreSQL.

JUnit condition reported: Environment variable [MAKERVERSE_TEST_DISPOSABLE_DATABASES] does not exist.

- `cleanupSkipsRowsLockedByConcurrentLifecycleTransaction`
- `exactRetentionCutoffIsEligibleForDeletion`
- `expiredPendingAccountCleanupDoesNotCascadeDeleteRetainedVerificationToken`
- `preAuthRecordsBecomeEligibleAtTheExactTwentyFourHourCutoff`
- `rejectsUnboundedOrOutOfRangeCleanupLimits`
- `retainsUntilPolicyBoundariesThenDeletesInBoundedRepeatableBatches`
- `usedAndRevokedVerificationAndResetTokensRemainUntilExactThirtyDayCutoff`

Total skipped on the host — 88.

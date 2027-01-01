package com.makerverse.platform.projects;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import java.sql.DriverManager;
import java.sql.Timestamp;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named = "MAKERVERSE_TEST_DISPOSABLE_DATABASES", matches = "true")
class PaperProjectPersistencePostgresIntegrationTest {
    private static final DateTimeFormatter DEADLINE = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSSSSS'Z'")
            .withZone(ZoneOffset.UTC);

    @BeforeEach
    void fenceOnlyTheSanctionedDisposableDatabaseBeforeEachPersistenceCase() throws Exception {
        String project = System.getenv("MAKERVERSE_E2E_PROJECT");
        String url = required("MAKERVERSE_TEST_DATABASE_URL");
        assertEquals("true", System.getenv("MAKERVERSE_TEST_DISPOSABLE_DATABASES"));
        assertTrue(project != null && project.matches("makerverse-e2e-[0-9a-f]{32}"),
                "clock fixture reset requires the runner's unique disposable Compose project");
        assertTrue(url.startsWith("jdbc:postgresql://database:5432/makerverse"),
                "clock fixture reset is limited to the Compose database service");
        try (var connection = DriverManager.getConnection(url, "makerverse_migrator",
                    required("MAKERVERSE_TEST_MIGRATOR_PASSWORD"));
             var statement = connection.createStatement();
             var database = statement.executeQuery("SELECT current_database()")) {
            assertTrue(database.next());
            assertEquals("makerverse", database.getString(1));
            database.close();
            assertEquals(1, statement.executeUpdate("UPDATE database_clock_watermark SET lifecycle_state='FENCED',"
                    + "lineage_id=NULL,authority_epoch=NULL,watermark_at=NULL,transition_id=NULL,"
                    + "provisioning_evidence_ref=NULL,initialized_at=NULL,updated_at=clock_timestamp() WHERE singleton"));
        }
    }

    @Test void ownerScopedRenameChangesMetadataOnlyAndPreservesSubmittedName() throws Exception {
        String url=required("MAKERVERSE_TEST_DATABASE_URL"),appPassword=required("MAKERVERSE_TEST_DATABASE_PASSWORD"),migrationPassword=required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        UUID owner=UUID.randomUUID(),projectId=UUID.randomUUID();
        seedMetadataProject(url,migrationPassword,owner,projectId,"before rename");
        var persistence=metadataPersistence(url,appPassword);
        try{
            var renamed=persistence.rename(owner,projectId,1,"  renamed name  ");
            assertEquals(projectId,renamed.projectId());assertEquals("  renamed name  ",renamed.name());
            assertEquals(2,renamed.metadataVersion());assertEquals(1,renamed.currentVersion());
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var statement=migration.createStatement()){
                assertEquals(0,count(statement,"SELECT count(*) FROM project_revision WHERE project_id='"+projectId+"'"));
                assertEquals(1,count(statement,"SELECT count(*) FROM project WHERE id='"+projectId+"' AND name='  renamed name  ' AND current_version=1 AND metadata_version=2"));
            }
        }finally{deleteMetadataProject(url,migrationPassword,owner,projectId);}
    }

    @Test void renameMasksForeignProjectsAndRejectsStaleMetadataVersion() throws Exception {
        String url=required("MAKERVERSE_TEST_DATABASE_URL"),appPassword=required("MAKERVERSE_TEST_DATABASE_PASSWORD"),migrationPassword=required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        UUID owner=UUID.randomUUID(),foreignOwner=UUID.randomUUID(),projectId=UUID.randomUUID();
        seedMetadataProject(url,migrationPassword,owner,projectId,"before rename");
        var persistence=metadataPersistence(url,appPassword);
        try{
            assertThrows(ProjectMetadataPersistence.ProjectNotFoundException.class,
                    ()->persistence.rename(foreignOwner,projectId,1,"foreign rename"));
            var conflict=assertThrows(ProjectMetadataPersistence.MetadataConflictException.class,
                    ()->persistence.rename(owner,projectId,2,"stale rename"));
            assertEquals(2,conflict.expectedVersion());assertEquals(1,conflict.currentVersion());
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var statement=migration.createStatement()){
                assertEquals(1,count(statement,"SELECT count(*) FROM project WHERE id='"+projectId+"' AND name='before rename' AND metadata_version=1"));
            }
        }finally{deleteMetadataProject(url,migrationPassword,owner,projectId);}
    }

    @Test void concurrentRenamesAgainstOneMetadataVersionHaveOneWinner() throws Exception {
        String url=required("MAKERVERSE_TEST_DATABASE_URL"),appPassword=required("MAKERVERSE_TEST_DATABASE_PASSWORD"),migrationPassword=required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        UUID owner=UUID.randomUUID(),projectId=UUID.randomUUID();
        seedMetadataProject(url,migrationPassword,owner,projectId,"before rename");
        var persistence=metadataPersistence(url,appPassword);var start=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);
        try{
            var first=pool.submit(()->renameAtVersionOne(persistence,start,owner,projectId,"first rename"));
            var second=pool.submit(()->renameAtVersionOne(persistence,start,owner,projectId,"second rename"));
            start.countDown();Object a=first.get(15,TimeUnit.SECONDS),b=second.get(15,TimeUnit.SECONDS);
            assertEquals(1,(a instanceof ProjectMetadataPersistence.ProjectMetadata?1:0)+(b instanceof ProjectMetadataPersistence.ProjectMetadata?1:0));
            assertEquals(1,(a instanceof ProjectMetadataPersistence.MetadataConflictException?1:0)+(b instanceof ProjectMetadataPersistence.MetadataConflictException?1:0));
            var jdbc=metadataJdbc(url,appPassword);
            assertEquals(2,jdbc.queryForObject("SELECT metadata_version FROM project WHERE id=? AND owner_user_id=?",Long.class,projectId,owner));
            String finalName=jdbc.queryForObject("SELECT name FROM project WHERE id=? AND owner_user_id=?",String.class,projectId,owner);
            assertTrue(List.of("first rename","second rename").contains(finalName));
            assertEquals(1,jdbc.queryForObject("SELECT current_version FROM project WHERE id=? AND owner_user_id=?",Long.class,projectId,owner));
        }finally{pool.shutdownNow();deleteMetadataProject(url,migrationPassword,owner,projectId);}
    }

    @Test void expiredNonCurrentRevisionsAreRemovedAtTheExactAgeInBoundedRepeatableBatches() throws Exception {
        String url=required("MAKERVERSE_TEST_DATABASE_URL"),migrationPassword=required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        UUID owner=UUID.randomUUID(),foreign=UUID.randomUUID(),lineage=UUID.randomUUID(),epoch=UUID.randomUUID();
        UUID projectId=UUID.randomUUID(),oldRevision=UUID.randomUUID(),exactRevision=UUID.randomUUID();
        UUID insideRevision=UUID.randomUUID(),currentRevision=UUID.randomUUID();
        UUID oldIntent=UUID.randomUUID(),exactIntent=UUID.randomUUID();
        Instant futureBoundary=Instant.now().plusSeconds(300);
        try {
            prepareDisposableOwnerAndClock(url,migrationPassword,owner,foreign,lineage,epoch);
            Instant boundary;
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);
                var update=migration.prepareStatement("UPDATE database_clock_watermark SET watermark_at=?,updated_at=clock_timestamp() WHERE singleton AND lifecycle_state='ACTIVE'")){
                update.setTimestamp(1,Timestamp.from(futureBoundary));assertEquals(1,update.executeUpdate());
                try(var statement=migration.createStatement();var result=statement.executeQuery("SELECT watermark_at FROM database_clock_watermark WHERE singleton")){
                    assertTrue(result.next());boundary=result.getTimestamp(1).toInstant();
                }
                seedRevisionRetentionProject(migration,owner,projectId,boundary,
                        List.of(oldRevision,exactRevision,insideRevision,currentRevision));
                seedPrunableRecovery(migration,owner,projectId,oldRevision,1,oldIntent,boundary);
                seedPrunableRecovery(migration,owner,projectId,exactRevision,2,exactIntent,boundary);
            }

            var cleanup=new ProjectRevisionRetention(new DriverManagerDataSource(url,"makerverse_app",required("MAKERVERSE_TEST_DATABASE_PASSWORD")),Duration.ofSeconds(10));
            assertEquals(1,cleanup.cleanupExpired(lineage,epoch,1),"first call is limited to one eligible revision");
            assertEquals(1,cleanup.cleanupExpired(lineage,epoch,1),"the exact 365-day cutoff is eligible on the next bounded call");
            assertEquals(0,cleanup.cleanupExpired(lineage,epoch,1),"repeated cleanup is safe and finds no further expired non-current rows");
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var statement=migration.createStatement()){
                assertEquals(0,count(statement,"SELECT count(*) FROM project_revision WHERE id IN ('"+oldRevision+"','"+exactRevision+"')"));
                assertEquals(1,count(statement,"SELECT count(*) FROM project_revision WHERE id='"+insideRevision+"'"),"revision just inside the age window is retained");
                assertEquals(1,count(statement,"SELECT count(*) FROM project_revision WHERE id='"+currentRevision+"'"),"the current revision is preserved even when old");
                assertEquals(1,count(statement,"SELECT count(*) FROM project WHERE id='"+projectId+"' AND current_version=4"),"cleanup does not advance or alter the project head");
                assertEquals(1,count(statement,"SELECT count(*) FROM mutation_recovery_record WHERE intent_id='"+oldIntent+"' AND result_revision_state='PRUNED'"));
                assertEquals(1,count(statement,"SELECT count(*) FROM mutation_recovery_record WHERE intent_id='"+exactIntent+"' AND result_revision_state='PRUNED'"));
            }
        } finally {
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var statement=migration.createStatement()){
                statement.execute("UPDATE database_clock_watermark SET lifecycle_state='FENCED',lineage_id=NULL,authority_epoch=NULL,watermark_at=NULL,transition_id=NULL,provisioning_evidence_ref=NULL,initialized_at=NULL,updated_at=clock_timestamp() WHERE singleton");
            }
        }
    }

    @Test void countCapKeepsBelowLimitProjectsAndPrunesOldestRowsInBoundedBatches() throws Exception {
        String url=required("MAKERVERSE_TEST_DATABASE_URL"),migrationPassword=required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        UUID owner=UUID.randomUUID(),foreign=UUID.randomUUID(),lineage=UUID.randomUUID(),epoch=UUID.randomUUID();
        UUID belowId=UUID.randomUUID(),aboveId=UUID.randomUUID(),firstIntent=UUID.randomUUID(),lastIntent=UUID.randomUUID();
        try {
            prepareDisposableOwnerAndClock(url,migrationPassword,owner,foreign,lineage,epoch);
            Instant boundary=readWatermark(url,migrationPassword);
            List<UUID> below,above;
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword)){
                below=seedRevisionCountProject(migration,owner,belowId,boundary,50,"BOOK");
                above=seedRevisionCountProject(migration,owner,aboveId,boundary,150,"BOOK");
                seedPrunableRecovery(migration,owner,aboveId,above.getFirst(),1,firstIntent,boundary);
                seedPrunableRecovery(migration,owner,aboveId,above.get(49),50,lastIntent,boundary);
            }
            var cleanup=new ProjectRevisionRetention(new DriverManagerDataSource(url,"makerverse_app",required("MAKERVERSE_TEST_DATABASE_PASSWORD")),Duration.ofSeconds(10));
            assertEquals(25,cleanup.cleanupExpired(lineage,epoch,25));
            assertEquals(25,cleanup.cleanupExpired(lineage,epoch,25));
            assertEquals(0,cleanup.cleanupExpired(lineage,epoch,25),"repeat cleanup does not delete below the cap");
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var statement=migration.createStatement()){
                assertEquals(50,count(statement,"SELECT count(*) FROM project_revision WHERE project_id='"+belowId+"'"),"projects below 100 retain every revision");
                assertEquals(100,count(statement,"SELECT count(*) FROM project_revision WHERE project_id='"+aboveId+"'"));
                assertEquals(0,count(statement,"SELECT count(*) FROM project_revision WHERE id IN ('"+above.getFirst()+"','"+above.get(49)+"')"),"oldest eligible revisions are pruned first");
                assertEquals(1,count(statement,"SELECT count(*) FROM project_revision WHERE id='"+above.get(50)+"'"));
                assertEquals(1,count(statement,"SELECT count(*) FROM project_revision WHERE project_id='"+aboveId+"' AND version=150"),"current revision is never removed");
                assertEquals(1,count(statement,"SELECT count(*) FROM mutation_recovery_record WHERE intent_id='"+firstIntent+"' AND result_revision_state='PRUNED'"));
                assertEquals(1,count(statement,"SELECT count(*) FROM mutation_recovery_record WHERE intent_id='"+lastIntent+"' AND result_revision_state='PRUNED'"));
            }
        } finally { fenceDisposableClock(url,migrationPassword); }
    }

    @Test void savePrunesOldestRevisionAtomicallyAndKeepsItsLiveReplayAvailable() throws Exception {
        String url=required("MAKERVERSE_TEST_DATABASE_URL"),appPassword=required("MAKERVERSE_TEST_DATABASE_PASSWORD"),migrationPassword=required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        UUID owner=UUID.randomUUID(),foreign=UUID.randomUUID(),lineage=UUID.randomUUID(),epoch=UUID.randomUUID();
        UUID projectId=UUID.randomUUID(),prunedIntent=UUID.randomUUID(),requestId=UUID.randomUUID();
        var mapper=new ObjectMapper();
        var persistence=new PaperProjectPersistence(new DriverManagerDataSource(url,"makerverse_app",appPassword),mapper,Duration.ofSeconds(10));
        String deadline=DEADLINE.format(Instant.now().plusSeconds(300));
        try {
            prepareDisposableOwnerAndClock(url,migrationPassword,owner,foreign,lineage,epoch);
            Instant boundary=readWatermark(url,migrationPassword);
            List<UUID> revisions;
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword)){
                revisions=seedRevisionCountProject(migration,owner,projectId,boundary,100,"PAPER");
                seedPrunableRecovery(migration,owner,projectId,revisions.getFirst(),1,prunedIntent,boundary);
            }
            var body=saveRequest(mapper,requestId,"CUBE",new String[]{"edge","25.0"},"PAPER_CARD_160","ISO_A4","PORTRAIT");
            ((tools.jackson.databind.node.ObjectNode)body).put("expectedVersion",100);
            var saved=persistence.save(owner,projectId,body,deadline,lineage,epoch);
            assertEquals(101,saved.version());
            assertFalse(saved.replayed());
            var replay=persistence.save(owner,projectId,body,deadline,lineage,epoch);
            assertTrue(replay.replayed());
            assertEquals(saved.revisionId(),replay.revisionId(),"exact live replay retains the original result revision");
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var statement=migration.createStatement()){
                assertEquals(100,count(statement,"SELECT count(*) FROM project_revision WHERE project_id='"+projectId+"'"),"SAVE and pruning commit atomically at the cap");
                assertEquals(1,count(statement,"SELECT count(*) FROM project_revision WHERE project_id='"+projectId+"' AND version=101"),"the new current revision is retained");
                assertEquals(0,count(statement,"SELECT count(*) FROM project_revision WHERE id='"+revisions.getFirst()+"'"),"oldest non-current revision was pruned");
                assertEquals(1,count(statement,"SELECT count(*) FROM mutation_recovery_record WHERE intent_id='"+prunedIntent+"' AND result_revision_state='PRUNED'"));
                assertEquals(1,count(statement,"SELECT count(*) FROM idempotency_record WHERE request_id='"+requestId+"' AND result_revision_id='"+saved.revisionId()+"'"));
            }
            assertTrue(persistence.getRevision(owner,projectId,revisions.getFirst()).isEmpty(),
                    "a pruned revision is indistinguishable from an absent revision");
        } finally { fenceDisposableClock(url,migrationPassword); }
    }

    @Test void retainedHistoricalRevisionReadIsExactOwnerScopedAndDoesNotExposeAbsentRows() throws Exception {
        String url=required("MAKERVERSE_TEST_DATABASE_URL"),appPassword=required("MAKERVERSE_TEST_DATABASE_PASSWORD"),migrationPassword=required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        UUID owner=UUID.randomUUID(),foreignOwner=UUID.randomUUID(),lineage=UUID.randomUUID(),epoch=UUID.randomUUID();
        var mapper=new ObjectMapper();
        var persistence=new PaperProjectPersistence(new org.springframework.jdbc.datasource.DriverManagerDataSource(url,"makerverse_app",appPassword),mapper,Duration.ofSeconds(10));
        String deadline=DEADLINE.format(Instant.now().plusSeconds(240));
        try {
            prepareDisposableOwnerAndClock(url,migrationPassword,owner,foreignOwner,lineage,epoch);
            var created=persistence.create(owner,UUID.randomUUID(),"revision read fixture","PAPER",deadline,lineage,epoch);
            var original=persistence.getRevision(owner,created.projectId(),created.revisionId()).orElseThrow();
            assertEquals(1L,original.version());
            assertEquals(created.fingerprint(),original.fingerprint());
            assertEquals(created.canonicalSnapshot(),original.canonicalSnapshot());

            var save=saveRequest(mapper,UUID.randomUUID(),"CUBE",new String[]{"edge","25.0"},"PAPER_CARD_160","ISO_A4","PORTRAIT");
            var current=persistence.save(owner,created.projectId(),save,deadline,lineage,epoch);
            var historical=persistence.getRevision(owner,created.projectId(),created.revisionId()).orElseThrow();
            assertEquals(1L,historical.version());
            assertEquals(created.fingerprint(),historical.fingerprint());
            assertEquals(2L,persistence.getRevision(owner,created.projectId(),current.revisionId()).orElseThrow().version());

            assertTrue(persistence.getRevision(foreignOwner,created.projectId(),created.revisionId()).isEmpty(),
                    "foreign-owner and missing revisions share the same empty result");
            assertTrue(persistence.getRevision(owner,UUID.randomUUID(),created.revisionId()).isEmpty(),
                    "a revision cannot be read through a different project identity");
            assertTrue(persistence.getRevision(owner,created.projectId(),UUID.randomUUID()).isEmpty(),
                    "unknown revisions return no result");
        } finally {
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var statement=migration.createStatement()){
                statement.execute("UPDATE database_clock_watermark SET lifecycle_state='FENCED',lineage_id=NULL,authority_epoch=NULL,watermark_at=NULL,transition_id=NULL,provisioning_evidence_ref=NULL,initialized_at=NULL,updated_at=clock_timestamp() WHERE singleton");
                statement.execute("DELETE FROM project WHERE owner_user_id='"+owner+"'");
            }
        }
    }

    @Test void paperRevisionRejectsTamperedStoredFingerprint() throws Exception {
        String url=required("MAKERVERSE_TEST_DATABASE_URL"),appPassword=required("MAKERVERSE_TEST_DATABASE_PASSWORD"),migrationPassword=required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        UUID owner=UUID.randomUUID(),foreign=UUID.randomUUID(),lineage=UUID.randomUUID(),epoch=UUID.randomUUID();
        var persistence=new PaperProjectPersistence(new DriverManagerDataSource(url,"makerverse_app",appPassword),new ObjectMapper(),Duration.ofSeconds(10));
        String deadline=DEADLINE.format(Instant.now().plusSeconds(240));
        try {
            prepareDisposableOwnerAndClock(url,migrationPassword,owner,foreign,lineage,epoch);
            var created=persistence.create(owner,UUID.randomUUID(),"integrity fixture","PAPER",deadline,lineage,epoch);
            assertTrue(persistence.getRevision(owner,created.projectId(),created.revisionId()).isPresent());
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);
                var statement=migration.prepareStatement("UPDATE project_revision SET configuration_hash=? WHERE id=?")) {
                statement.setBytes(1,new byte[32]);
                statement.setObject(2,created.revisionId());
                assertEquals(1,statement.executeUpdate());
            }
            assertThrows(PaperProjectPersistence.PersistenceIntegrityException.class,
                    () -> persistence.getRevision(owner,created.projectId(),created.revisionId()));
            assertTrue(persistence.getRevision(foreign,created.projectId(),created.revisionId()).isEmpty());
        } finally {
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var statement=migration.createStatement()){
                statement.execute("UPDATE database_clock_watermark SET lifecycle_state='FENCED',lineage_id=NULL,authority_epoch=NULL,watermark_at=NULL,transition_id=NULL,provisioning_evidence_ref=NULL,initialized_at=NULL,updated_at=clock_timestamp() WHERE singleton");
                statement.execute("DELETE FROM project WHERE owner_user_id='"+owner+"'");
            }
        }
    }

    @Test void liveReplayReceiptsAllowTemporaryOverflowThenExpireIntoBoundedReclamation() throws Exception {
        String url=required("MAKERVERSE_TEST_DATABASE_URL"),appPassword=required("MAKERVERSE_TEST_DATABASE_PASSWORD"),migrationPassword=required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        UUID owner=UUID.randomUUID(),foreign=UUID.randomUUID(),lineage=UUID.randomUUID(),epoch=UUID.randomUUID();
        UUID projectId=UUID.randomUUID(),firstIntent=UUID.randomUUID(),secondIntent=UUID.randomUUID();
        try {
            prepareDisposableOwnerAndClock(url,migrationPassword,owner,foreign,lineage,epoch);
            var cleanup=new ProjectRevisionRetention(new DriverManagerDataSource(url,"makerverse_app",appPassword),Duration.ofSeconds(10));
            Instant boundary=readWatermark(url,migrationPassword);
            List<UUID> revisions;
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword)){
                revisions=seedRevisionCountProject(migration,owner,projectId,boundary,105,"PAPER");
                // Simulate valid 24-hour receipts that are close to expiry, so this test
                // can observe both sides of the real database-time eligibility boundary.
                seedSaveReceipts(migration,owner,projectId,revisions.subList(0,104),boundary.plusSeconds(5));
                seedPrunableRecovery(migration,owner,projectId,revisions.getFirst(),1,firstIntent,boundary);
                seedPrunableRecovery(migration,owner,projectId,revisions.get(1),2,secondIntent,boundary);
            }
            assertEquals(0,cleanup.cleanupExpired(lineage,epoch,2),"live SAVE receipts temporarily permit more than 100 revisions");
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var statement=migration.createStatement()){
                assertEquals(105,count(statement,"SELECT count(*) FROM project_revision WHERE project_id='"+projectId+"'"));
                assertEquals(104,count(statement,"SELECT count(*) FROM idempotency_record WHERE resource_id='"+projectId+"'"),"live receipts are not deleted to enforce the cap");
            }
            Thread.sleep(6000);
            assertEquals(2,cleanup.cleanupExpired(lineage,epoch,2));
            assertEquals(2,cleanup.cleanupExpired(lineage,epoch,2));
            assertEquals(1,cleanup.cleanupExpired(lineage,epoch,2));
            assertEquals(0,cleanup.cleanupExpired(lineage,epoch,2),"cleanup is repeatable after all excess revisions are eligible");
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var statement=migration.createStatement()){
                assertEquals(100,count(statement,"SELECT count(*) FROM project_revision WHERE project_id='"+projectId+"'"));
                assertEquals(1,count(statement,"SELECT count(*) FROM project_revision WHERE project_id='"+projectId+"' AND version=105"),"current revision survives overflow reclamation");
                assertEquals(99,count(statement,"SELECT count(*) FROM idempotency_record WHERE resource_id='"+projectId+"'"),"expired receipts attached to pruned rows cascade only after expiry");
                assertEquals(1,count(statement,"SELECT count(*) FROM mutation_recovery_record WHERE intent_id='"+firstIntent+"' AND result_revision_state='PRUNED'"));
                assertEquals(1,count(statement,"SELECT count(*) FROM mutation_recovery_record WHERE intent_id='"+secondIntent+"' AND result_revision_state='PRUNED'"));
            }
        } finally {
            try {
                // Remove only this fixture's project. Global scheduled cleanup can
                // encounter unrelated receipts and must not be used for isolation.
                try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);
                    var statement=migration.createStatement()) {
                    statement.execute("DELETE FROM project WHERE id='"+projectId+"' AND owner_user_id='"+owner+"'");
                }
            } finally {
                // Always leave the shared disposable clock in the fenced state, including
                // when a fixture cleanup assertion or bounded cleanup call fails.
                fenceDisposableClock(url,migrationPassword);
            }
        }
    }

    @Test void concurrentRevisionCleanupCallsConvergeWithoutPruningCurrentRevision() throws Exception {
        String url=required("MAKERVERSE_TEST_DATABASE_URL"),migrationPassword=required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        UUID owner=UUID.randomUUID(),foreign=UUID.randomUUID(),lineage=UUID.randomUUID(),epoch=UUID.randomUUID(),projectId=UUID.randomUUID();
        try {
            prepareDisposableOwnerAndClock(url,migrationPassword,owner,foreign,lineage,epoch);
            Instant boundary=readWatermark(url,migrationPassword);
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword)){
                seedRevisionCountProject(migration,owner,projectId,boundary,205,"BOOK");
            }
            var cleanup=new ProjectRevisionRetention(new DriverManagerDataSource(url,"makerverse_app",required("MAKERVERSE_TEST_DATABASE_PASSWORD")),Duration.ofSeconds(15));
            var start=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);
            try {
                var first=pool.submit(()->{assertTrue(start.await(5,TimeUnit.SECONDS));return cleanup.cleanupExpired(lineage,epoch,500);});
                var second=pool.submit(()->{assertTrue(start.await(5,TimeUnit.SECONDS));return cleanup.cleanupExpired(lineage,epoch,500);});
                start.countDown();int removed=first.get(25,TimeUnit.SECONDS)+second.get(25,TimeUnit.SECONDS);
                assertEquals(105,removed,"the fence serializes cleanup and the cap removes only the excess");
            } finally { pool.shutdownNow(); }
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var statement=migration.createStatement()){
                assertEquals(100,count(statement,"SELECT count(*) FROM project_revision WHERE project_id='"+projectId+"'"));
                assertEquals(1,count(statement,"SELECT count(*) FROM project_revision WHERE project_id='"+projectId+"' AND version=205"));
            }
        } finally { fenceDisposableClock(url,migrationPassword); }
    }

    @Test void confirmedProjectDeletionIsOwnerScopedAndRetiresReceiptsAtomically() throws Exception {
        String url=required("MAKERVERSE_TEST_DATABASE_URL"),appPassword=required("MAKERVERSE_TEST_DATABASE_PASSWORD"),migrationPassword=required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        UUID owner=UUID.randomUUID(),foreignOwner=UUID.randomUUID(),lineage=UUID.randomUUID(),epoch=UUID.randomUUID(),operationId=UUID.randomUUID();
        String deadline=DEADLINE.format(Instant.now().plusSeconds(240));
        var paper=new PaperProjectPersistence(new DriverManagerDataSource(url,"makerverse_app",appPassword),new ObjectMapper(),Duration.ofSeconds(10));
        var metadata=metadataPersistence(url,appPassword);
        try{
            prepareDisposableOwnerAndClock(url,migrationPassword,owner,foreignOwner,lineage,epoch);
            var project=paper.create(owner,operationId,"deletion fixture","PAPER",deadline,lineage,epoch);
            assertThrows(ProjectMetadataPersistence.ProjectNotFoundException.class,
                    ()->metadata.deletePermanently(foreignOwner,project.projectId(),1,true,lineage,epoch));
            assertThrows(ProjectMetadataPersistence.ConfirmationRequiredException.class,
                    ()->metadata.deletePermanently(owner,project.projectId(),1,false,lineage,epoch));
            var stale=assertThrows(ProjectMetadataPersistence.MetadataConflictException.class,
                    ()->metadata.deletePermanently(owner,project.projectId(),2,true,lineage,epoch));
            assertEquals(2,stale.expectedVersion());assertEquals(1,stale.currentVersion());
            assertTrue(paper.get(owner,project.projectId()).isPresent());

            metadata.deletePermanently(owner,project.projectId(),1,true,lineage,epoch);
            assertTrue(paper.get(owner,project.projectId()).isEmpty());
            assertThrows(ProjectMetadataPersistence.ProjectNotFoundException.class,
                    ()->metadata.deletePermanently(owner,project.projectId(),1,true,lineage,epoch));
            assertThrows(PaperProjectPersistence.ProjectRetiredException.class,
                    ()->paper.create(owner,operationId,"deletion fixture","PAPER",deadline,lineage,epoch));
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var statement=migration.createStatement()){
                assertEquals(0,count(statement,"SELECT count(*) FROM project WHERE id='"+project.projectId()+"'"));
                assertEquals(0,count(statement,"SELECT count(*) FROM project_revision WHERE project_id='"+project.projectId()+"'"));
                assertEquals(0,count(statement,"SELECT count(*) FROM paper_configuration WHERE revision_id='"+project.revisionId()+"'"));
                assertEquals(1,count(statement,"SELECT count(*) FROM project_operation_receipt WHERE owner_user_id='"+owner+"' AND operation_id='"+operationId+"' AND result_deleted_at IS NOT NULL AND expires_at=result_deleted_at+INTERVAL '30 days'"));
                assertEquals(1,count(statement,"SELECT count(*) FROM mutation_recovery_record WHERE owner_user_id='"+owner+"' AND operation_id='"+operationId+"' AND state='COMMITTED' AND result_project_state='DELETED' AND result_revision_state='DELETED'"));
            }
        }finally{try(var c=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var s=c.createStatement()){s.execute("UPDATE database_clock_watermark SET lifecycle_state='FENCED',lineage_id=NULL,authority_epoch=NULL,watermark_at=NULL,transition_id=NULL,provisioning_evidence_ref=NULL,initialized_at=NULL,updated_at=clock_timestamp() WHERE singleton");s.execute("DELETE FROM project WHERE owner_user_id='"+owner+"'");}}
    }

    @Test void expiredDeletionReceiptsAreRemovedInBoundedBatchesOnly() throws Exception {
        String url=required("MAKERVERSE_TEST_DATABASE_URL"),appPassword=required("MAKERVERSE_TEST_DATABASE_PASSWORD"),migrationPassword=required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        UUID owner=UUID.randomUUID(),foreignOwner=UUID.randomUUID(),lineage=UUID.randomUUID(),epoch=UUID.randomUUID();
        UUID retiredOperation=UUID.randomUUID(),activeOperation=UUID.randomUUID();
        String deadline=DEADLINE.format(Instant.now().plusSeconds(240));
        var paper=new PaperProjectPersistence(new DriverManagerDataSource(url,"makerverse_app",appPassword),new ObjectMapper(),Duration.ofSeconds(10));
        var metadata=metadataPersistence(url,appPassword);
        try{
            prepareDisposableOwnerAndClock(url,migrationPassword,owner,foreignOwner,lineage,epoch);
            var retired=paper.create(owner,retiredOperation,"retired receipt","PAPER",deadline,lineage,epoch);
            var active=paper.create(owner,activeOperation,"active receipt","PAPER",deadline,lineage,epoch);
            metadata.deletePermanently(owner,retired.projectId(),1,true,lineage,epoch);
            assertEquals(0,metadata.cleanupExpiredOperationReceipts(lineage,epoch,1));
            assertThrows(IllegalArgumentException.class,()->metadata.cleanupExpiredOperationReceipts(lineage,epoch,0));
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var update=migration.prepareStatement("WITH expired AS (SELECT clock_timestamp()-INTERVAL '31 days' AS deleted_at) UPDATE project_operation_receipt r SET result_deleted_at=expired.deleted_at,expires_at=expired.deleted_at+INTERVAL '30 days' FROM expired WHERE r.owner_user_id=? AND r.operation_id=?")){
                update.setObject(1,owner);update.setObject(2,retiredOperation);assertEquals(1,update.executeUpdate());
            }
            assertEquals(1,metadata.cleanupExpiredOperationReceipts(lineage,epoch,1));
            assertEquals(0,metadata.cleanupExpiredOperationReceipts(lineage,epoch,1));
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var statement=migration.createStatement()){
                assertEquals(0,count(statement,"SELECT count(*) FROM project_operation_receipt WHERE owner_user_id='"+owner+"' AND operation_id='"+retiredOperation+"'"));
                assertEquals(1,count(statement,"SELECT count(*) FROM project_operation_receipt WHERE owner_user_id='"+owner+"' AND operation_id='"+activeOperation+"' AND result_deleted_at IS NULL AND expires_at IS NULL"));
                assertEquals(1,count(statement,"SELECT count(*) FROM project WHERE id='"+active.projectId()+"'"));
            }
        }finally{try(var c=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var s=c.createStatement()){s.execute("UPDATE database_clock_watermark SET lifecycle_state='FENCED',lineage_id=NULL,authority_epoch=NULL,watermark_at=NULL,transition_id=NULL,provisioning_evidence_ref=NULL,initialized_at=NULL,updated_at=clock_timestamp() WHERE singleton");s.execute("DELETE FROM project WHERE owner_user_id='"+owner+"'");}}
    }

    private static Object renameAtVersionOne(ProjectMetadataPersistence persistence,CountDownLatch start,
                                             UUID owner,UUID projectId,String name){
        try{assertTrue(start.await(5,TimeUnit.SECONDS));return persistence.rename(owner,projectId,1,name);}
        catch(RuntimeException failure){return failure;}
        catch(InterruptedException interrupted){Thread.currentThread().interrupt();return interrupted;}
    }

    private static ProjectMetadataPersistence metadataPersistence(String url,String password){
        var dataSource=new DriverManagerDataSource(url,"makerverse_app",password);
        return new ProjectMetadataPersistence(new JdbcTemplate(dataSource),
                new TransactionTemplate(new DataSourceTransactionManager(dataSource)), dataSource);
    }

    private static JdbcTemplate metadataJdbc(String url,String password){
        return new JdbcTemplate(new DriverManagerDataSource(url,"makerverse_app",password));
    }

    private static void seedRevisionRetentionProject(java.sql.Connection connection,UUID owner,UUID projectId,
                                                     Instant boundary,List<UUID> revisionIds)throws Exception{
        boolean autoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
        try(var project=connection.prepareStatement("INSERT INTO project(id,owner_user_id,studio_type,name,created_at,updated_at,current_version,metadata_version) VALUES (?,?,'BOOK','revision retention fixture',?,?,4,1)")){
            project.setObject(1,projectId);project.setObject(2,owner);project.setTimestamp(3,Timestamp.from(boundary.minusSeconds(86400)));project.setTimestamp(4,Timestamp.from(boundary.minusSeconds(86400)));assertEquals(1,project.executeUpdate());
        }
        Instant cutoff=boundary.minus(Duration.ofHours(8760));
        Instant[] times={cutoff.minusNanos(1000),cutoff,cutoff.plusNanos(1000),cutoff.minus(Duration.ofDays(100))};
        try(var revision=connection.prepareStatement("INSERT INTO project_revision(id,project_id,owner_user_id,version,studio_type,studio_schema_version,derivation_version,created_at,configuration_hash,canonical_profile,canonical_snapshot,profile_snapshots) VALUES (?,?,?,?,'BOOK',1,'BOOK-DIGITAL-1',?,?,'MAKERVERSE-CONFIG-CANON-1',?,'[]'::jsonb)")){
            for(int i=0;i<revisionIds.size();i++){
                revision.setObject(1,revisionIds.get(i));revision.setObject(2,projectId);revision.setObject(3,owner);revision.setLong(4,i+1L);
                revision.setTimestamp(5,Timestamp.from(times[i]));revision.setBytes(6,BookRevisionTestFixture.HASH);
                revision.setBytes(7,BookRevisionTestFixture.SNAPSHOT);revision.addBatch();
            }
            assertEquals(4,revision.executeBatch().length);
        }
        for (UUID revision : revisionIds) BookRevisionTestFixture.subtype(connection, revision);
        connection.commit();
        } catch (Exception failure) {
            connection.rollback();
            throw failure;
        } finally {
            connection.setAutoCommit(autoCommit);
        }
    }

    private static List<UUID> seedRevisionCountProject(java.sql.Connection connection,UUID owner,UUID projectId,
                                                       Instant boundary,int revisionCount,String studio)throws Exception{
        Instant created=boundary.minusSeconds(revisionCount+3600L);
        boolean autoCommit=connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            try(var project=connection.prepareStatement("INSERT INTO project(id,owner_user_id,studio_type,name,created_at,updated_at,current_version,metadata_version) VALUES (?,?,?, 'revision count fixture',?,?,?,?)")){
                project.setObject(1,projectId);project.setObject(2,owner);project.setString(3,studio);
                project.setTimestamp(4,Timestamp.from(created));project.setTimestamp(5,Timestamp.from(boundary));
                project.setLong(6,revisionCount);project.setLong(7,revisionCount);assertEquals(1,project.executeUpdate());
            }
            List<UUID> ids=new ArrayList<>(revisionCount);
            ObjectMapper mapper=new ObjectMapper();
            tools.jackson.databind.JsonNode configuration=null,profileSnapshots=null;
            PaperCanonicalizer.Result canonical=null;
            if("PAPER".equals(studio)){
                configuration=mapper.readTree("""
                        {"studio":"PAPER","modelFamily":"CUBE","dimensions":{"unit":"mm","parameters":{"edge":"1.0"}},
                         "stock":{"source":"PROFILE","profile":{"code":"PAPER_CARD_160","version":1}},
                         "sheet":{"source":"PROFILE","profile":{"code":"ISO_A4","version":1},"orientation":"PORTRAIT"}}
                        """);
                profileSnapshots=mapper.readTree("""
                        [{"kind":"MATERIAL","code":"PAPER_CARD_160","version":1,"values":{"category":"CARD","gsm":"160","thickness":{"value":"0.2","unit":"mm"}}},
                         {"kind":"SHEET","code":"ISO_A4","version":1,"values":{"width":"210","height":"297","unit":"mm","orientations":["LANDSCAPE","PORTRAIT"]}}]
                        """);
                canonical=PaperCanonicalizer.canonicalizeWireDraft(configuration,"PAPER-GEOMETRY-NET-1",profileSnapshots,null);
            }
            String revisionSql="PAPER".equals(studio)
                    ? "INSERT INTO project_revision(id,project_id,owner_user_id,version,studio_type,studio_schema_version,derivation_version,created_at,configuration_hash,canonical_profile,canonical_snapshot,profile_snapshots) VALUES (?,?,?,?,'PAPER',1,'PAPER-GEOMETRY-NET-1',?,?, 'MAKERVERSE-CONFIG-CANON-1',?,?::jsonb)"
                    : "INSERT INTO project_revision(id,project_id,owner_user_id,version,studio_type,studio_schema_version,derivation_version,created_at,configuration_hash,canonical_profile,canonical_snapshot,profile_snapshots) VALUES (?,?,?,?,'BOOK',1,'BOOK-DIGITAL-1',?,?,'MAKERVERSE-CONFIG-CANON-1',?,'[]'::jsonb)";
            try(var revision=connection.prepareStatement(revisionSql)){
                for(int version=1;version<=revisionCount;version++){
                    UUID id=UUID.randomUUID();ids.add(id);
                    revision.setObject(1,id);revision.setObject(2,projectId);revision.setObject(3,owner);revision.setLong(4,version);
                    if("PAPER".equals(studio)){
                        revision.setTimestamp(5,Timestamp.from(boundary.minusSeconds(revisionCount-version+1L)));
                        revision.setBytes(6,canonical.sha256());revision.setBytes(7,canonical.canonicalJson().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                        revision.setString(8,profileSnapshots.toString());
                    } else {
                        revision.setTimestamp(5,Timestamp.from(boundary.minusSeconds(revisionCount-version+1L)));
                        revision.setBytes(6,BookRevisionTestFixture.HASH);
                        revision.setBytes(7,BookRevisionTestFixture.SNAPSHOT);
                    }
                    revision.addBatch();
                }
                assertEquals(revisionCount,revision.executeBatch().length);
            }
            if("PAPER".equals(studio)){
                try(var subtype=connection.prepareStatement("INSERT INTO paper_configuration(revision_id,studio_type,model_family,dimensions,stock_source,stock_profile_code,stock_profile_version,sheet_source,sheet_profile_code,sheet_profile_version,sheet_orientation) VALUES (?,'PAPER','CUBE',?::jsonb,'PROFILE','PAPER_CARD_160',1,'PROFILE','ISO_A4',1,'PORTRAIT')")){
                    for(int index=0;index<ids.size();index++){
                        subtype.setObject(1,ids.get(index));subtype.setString(2,configuration.path("dimensions").toString());subtype.addBatch();
                    }
                    assertEquals(revisionCount,subtype.executeBatch().length);
                }
            }
            if ("BOOK".equals(studio)) for (UUID revision : ids) BookRevisionTestFixture.subtype(connection, revision);
            connection.commit();
            return ids;
        } catch(Exception failure) {
            connection.rollback();
            throw failure;
        } finally {
            connection.setAutoCommit(autoCommit);
        }
    }

    private static void seedSaveReceipts(java.sql.Connection connection,UUID owner,UUID projectId,
                                         List<UUID> revisionIds,Instant expiresAt)throws Exception{
        String route="PUT /projects/"+projectId+"/configuration";
        Instant created=expiresAt.minusSeconds(86400);
        try(var receipt=connection.prepareStatement("INSERT INTO idempotency_record(id,user_id,route_key,request_id,request_hash,request_encoding_version,resource_id,result_version,result_revision_id,created_at,expires_at) VALUES (?,?,?,?,?,1,?,?,?,?,?)")){
            for(int i=0;i<revisionIds.size();i++){
                receipt.setObject(1,UUID.randomUUID());receipt.setObject(2,owner);receipt.setString(3,route);
                receipt.setObject(4,UUID.randomUUID());receipt.setBytes(5,new byte[32]);receipt.setObject(6,projectId);
                receipt.setLong(7,i+1L);receipt.setObject(8,revisionIds.get(i));
                receipt.setTimestamp(9,Timestamp.from(created));receipt.setTimestamp(10,Timestamp.from(expiresAt));receipt.addBatch();
            }
            assertEquals(revisionIds.size(),receipt.executeBatch().length);
        }
    }

    private static Instant readWatermark(String url,String migratorPassword)throws Exception{
        try(var connection=DriverManager.getConnection(url,"makerverse_migrator",migratorPassword);
            var statement=connection.createStatement();var result=statement.executeQuery("SELECT watermark_at FROM database_clock_watermark WHERE singleton AND lifecycle_state='ACTIVE'")){
            assertTrue(result.next());return result.getTimestamp(1).toInstant();
        }
    }

    private static void fenceDisposableClock(String url,String migratorPassword)throws Exception{
        try(var connection=DriverManager.getConnection(url,"makerverse_migrator",migratorPassword);
            var statement=connection.createStatement()){
            statement.execute("UPDATE database_clock_watermark SET lifecycle_state='FENCED',lineage_id=NULL,authority_epoch=NULL,watermark_at=NULL,transition_id=NULL,provisioning_evidence_ref=NULL,initialized_at=NULL,updated_at=clock_timestamp() WHERE singleton");
        }
    }

    private static void seedPrunableRecovery(java.sql.Connection connection,UUID owner,UUID projectId,
                                             UUID revisionId,long version,UUID intentId,Instant boundary)throws Exception{
        Instant committed=boundary.minus(Duration.ofDays(365));UUID requestId=UUID.randomUUID();byte[] hash=new byte[32];
        boolean autoCommit=connection.getAutoCommit();connection.setAutoCommit(false);
        try{
            try(var record=connection.prepareStatement("""
                    INSERT INTO mutation_recovery_record(intent_id,owner_user_id,kind,operation_id,request_id,project_id,
                      source_project_id,route_scope,request_hash,not_after,created_at,state_changed_at,state,attempt_count,
                      result_project_id,result_project_state,result_version,result_revision_id,result_revision_state,committed_at)
                    VALUES (?,?,'SAVE',NULL,?,?,NULL,?,?,?,?,?,'COMMITTED',1,?,'ACTIVE',?,?,'AVAILABLE',?)
                    """)){
                record.setObject(1,intentId);record.setObject(2,owner);record.setObject(3,requestId);record.setObject(4,projectId);
                record.setString(5,"PUT /projects/"+projectId+"/configuration");record.setBytes(6,hash);
                record.setTimestamp(7,Timestamp.from(committed));record.setTimestamp(8,Timestamp.from(committed));
                record.setTimestamp(9,Timestamp.from(committed));record.setObject(10,projectId);record.setLong(11,version);
                record.setObject(12,revisionId);record.setTimestamp(13,Timestamp.from(committed));
                assertEquals(1,record.executeUpdate());
            }
            try(var attempt=connection.prepareStatement("""
                    INSERT INTO mutation_recovery_attempt(intent_id,attempt_number,delivery_request_id,request_hash,state,started_at,state_changed_at,finished_at)
                    VALUES (?,1,?,?,'COMMITTED',?,?,?)
                    """)){
                attempt.setObject(1,intentId);attempt.setObject(2,UUID.randomUUID());attempt.setBytes(3,hash);
                attempt.setTimestamp(4,Timestamp.from(committed.minusSeconds(1)));attempt.setTimestamp(5,Timestamp.from(committed));
                attempt.setTimestamp(6,Timestamp.from(committed));assertEquals(1,attempt.executeUpdate());
            }
            connection.commit();
        }catch(Exception failure){connection.rollback();throw failure;}
        finally{connection.setAutoCommit(autoCommit);}
    }

    private static void seedMetadataProject(String url,String migratorPassword,UUID owner,UUID projectId,String name)throws Exception{
        Instant now=Instant.now(),created=now.minusSeconds(86400);
        try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migratorPassword)){
            try(var user=migration.prepareStatement("""
                    INSERT INTO app_user(id,email_normalized,registration_status,email_verified_at,
                      registration_expires_at,password_hash,credential_version,created_at,updated_at,password_changed_at)
                    VALUES (?,?,'ACTIVE',?,NULL,'synthetic-test-hash',1,?,?,?)
                    """)){
                user.setObject(1,owner);user.setString(2,owner+"@example.test");user.setTimestamp(3,Timestamp.from(created));
                user.setTimestamp(4,Timestamp.from(created));user.setTimestamp(5,Timestamp.from(created));user.setTimestamp(6,Timestamp.from(created));
                assertEquals(1,user.executeUpdate());
            }
            try(var project=migration.prepareStatement("""
                    INSERT INTO project(id,owner_user_id,studio_type,name,created_at,updated_at)
                    VALUES (?,?,'PAPER',?,?,?)
                    """)){
                project.setObject(1,projectId);project.setObject(2,owner);project.setString(3,name);
                project.setTimestamp(4,Timestamp.from(created));project.setTimestamp(5,Timestamp.from(created));
                assertEquals(1,project.executeUpdate());
            }
        }
    }

    private static void deleteMetadataProject(String url,String migratorPassword,UUID owner,UUID projectId)throws Exception{
        try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migratorPassword)){
            try(var deleteProject=migration.prepareStatement("DELETE FROM project WHERE id=? AND owner_user_id=?")){
                deleteProject.setObject(1,projectId);deleteProject.setObject(2,owner);deleteProject.executeUpdate();
            }
            try(var deleteOwner=migration.prepareStatement("DELETE FROM app_user WHERE id=?")){
                deleteOwner.setObject(1,owner);deleteOwner.executeUpdate();
            }
        }
    }

    @Test
    void savesAllApprovedFamiliesAndProfilePairsAndRoundTripsCustomMaterialAndMargins() throws Exception {
        String url=required("MAKERVERSE_TEST_DATABASE_URL"),appPassword=required("MAKERVERSE_TEST_DATABASE_PASSWORD"),migrationPassword=required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        UUID owner=UUID.randomUUID(),foreign=UUID.randomUUID(),lineage=UUID.randomUUID(),epoch=UUID.randomUUID(),createId=UUID.randomUUID();
        String deadline=DEADLINE.format(Instant.now().plusSeconds(240));var mapper=new ObjectMapper();var ds=new org.springframework.jdbc.datasource.DriverManagerDataSource(url,"makerverse_app",appPassword);var persistence=new PaperProjectPersistence(ds,mapper,Duration.ofSeconds(10));
        try{
            prepareDisposableOwnerAndClock(url,migrationPassword,owner,foreign,lineage,epoch);
            String[] families={"CUBOID","TRIANGULAR_PRISM","SQUARE_PYRAMID","CUBE"};
            String[][] dimensions={{"width","100.0","depth","60.0","height","30.0"},{"a","20.0","b","20.0","c","20.0","length","50.0"},{"baseEdge","40.0","height","60.0"},{"edge","25.0"}};
            String[] materials={"PAPER_OFFICE_80","PAPER_CARD_160","PAPER_CARD_250"};String[] sheets={"ISO_A4","ISO_A3"};
            for(int familyIndex=0;familyIndex<families.length;familyIndex++)for(String material:materials)for(String sheet:sheets){
                var project=persistence.create(owner,UUID.randomUUID(),"family matrix","PAPER",deadline,lineage,epoch);
                UUID requestId=UUID.randomUUID();var request=saveRequest(mapper,requestId,families[familyIndex],dimensions[familyIndex],material,sheet,"LANDSCAPE");
                var saved=persistence.save(owner,project.projectId(),request,deadline,lineage,epoch);
                assertEquals(2,saved.version());assertEquals(families[familyIndex],saved.configuration().path("modelFamily").asText());
                assertEquals(material,saved.profileSnapshots().get(0).path("code").asText());
                assertEquals(sheet,saved.profileSnapshots().get(1).path("code").asText());
                assertTrue(persistence.get(owner,project.projectId()).isPresent());
            }
            var project=persistence.create(owner,UUID.randomUUID(),"custom stock sheet","PAPER",deadline,lineage,epoch);
            UUID requestId=UUID.randomUUID();var custom=mapper.readTree("""
                    {"requestId":"%s","expectedVersion":1,"studioSchemaVersion":1,"derivationVersion":"PAPER-GEOMETRY-NET-1",
                     "configuration":{"studio":"PAPER","modelFamily":"CUBE","dimensions":{"unit":"mm","parameters":{"edge":"25.0"}},
                     "stock":{"source":"CUSTOM","category":"CARD","name":"handmade","gsm":"275.0","thickness":{"value":"0.45","unit":"mm"}},
                     "sheet":{"source":"CUSTOM","width":"250.0","height":"300.0","unit":"mm","orientation":"LANDSCAPE",
                     "margins":{"unit":"mm","top":"0","right":"10.0","bottom":"5","left":"10"}}}}
                    """.formatted(requestId));
            var saved=persistence.save(owner,project.projectId(),custom,deadline,lineage,epoch);
            assertEquals("275",saved.configuration().path("stock").path("gsm").asText());
            assertEquals("0.45",saved.configuration().path("stock").path("thickness").path("value").asText());
            assertEquals("250",saved.configuration().path("sheet").path("width").asText());
            assertEquals("LANDSCAPE",saved.configuration().path("sheet").path("orientation").asText());
            assertEquals("0",saved.configuration().path("sheet").path("margins").path("top").asText());
            assertEquals(0,saved.profileSnapshots().size());assertTrue(persistence.get(owner,project.projectId()).isPresent());
            var zeroArea=mapper.readTree("""
                    {"requestId":"%s","expectedVersion":2,"studioSchemaVersion":1,"derivationVersion":"PAPER-GEOMETRY-NET-1",
                     "configuration":{"studio":"PAPER","modelFamily":"CUBE","dimensions":{"unit":"mm","parameters":{"edge":"25.0"}},
                     "stock":{"source":"PROFILE","profile":{"code":"PAPER_CARD_160","version":1}},
                     "sheet":{"source":"CUSTOM","width":"20.0","height":"30.0","unit":"mm","orientation":"PORTRAIT",
                     "margins":{"unit":"mm","top":"15.0","bottom":"15.0","left":"0","right":"0"}}}}
                    """.formatted(UUID.randomUUID()));
            var blocked=persistence.save(owner,project.projectId(),zeroArea,deadline,lineage,epoch);
            assertEquals(3,blocked.version());assertEquals("ZERO_PRINTABLE_AREA",blocked.layoutAssessment().findings().getFirst().code());
            var zeroReadback=persistence.get(owner,project.projectId()).orElseThrow();
            assertEquals(3,zeroReadback.currentVersion());assertEquals("ZERO_PRINTABLE_AREA",zeroReadback.layoutAssessment().findings().getFirst().code());
            var nonFit=mapper.readTree("""
                    {"requestId":"%s","expectedVersion":3,"studioSchemaVersion":1,"derivationVersion":"PAPER-GEOMETRY-NET-1",
                     "configuration":{"studio":"PAPER","modelFamily":"CUBE","dimensions":{"unit":"mm","parameters":{"edge":"25.0"}},
                     "stock":{"source":"PROFILE","profile":{"code":"PAPER_CARD_160","version":1}},
                     "sheet":{"source":"CUSTOM","width":"20.0","height":"20.0","unit":"mm","orientation":"PORTRAIT",
                     "margins":{"unit":"mm","top":"0","right":"0","bottom":"0","left":"0"}}}}
                    """.formatted(UUID.randomUUID()));
            var nonFitSaved=persistence.save(owner,project.projectId(),nonFit,deadline,lineage,epoch);
            assertEquals("LAYOUT_DOES_NOT_FIT",nonFitSaved.layoutAssessment().findings().getFirst().code());
            assertEquals("LAYOUT_DOES_NOT_FIT",persistence.get(owner,project.projectId()).orElseThrow().layoutAssessment().findings().getFirst().code());
        }finally{
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var statement=migration.createStatement()){
                statement.execute("UPDATE database_clock_watermark SET lifecycle_state='FENCED', lineage_id=NULL, authority_epoch=NULL, watermark_at=NULL, transition_id=NULL, provisioning_evidence_ref=NULL, initialized_at=NULL, updated_at=clock_timestamp() WHERE singleton");
                statement.execute("DELETE FROM project WHERE owner_user_id='"+owner+"'");
            }
        }
    }

    private static tools.jackson.databind.JsonNode saveRequest(ObjectMapper mapper,UUID requestId,String family,String[] dimensions,String material,String sheet,String orientation)throws Exception{
        var root=mapper.createObjectNode();root.put("requestId",requestId.toString());root.put("expectedVersion",1);root.put("studioSchemaVersion",1);root.put("derivationVersion","PAPER-GEOMETRY-NET-1");
        var config=root.putObject("configuration");config.put("studio","PAPER");config.put("modelFamily",family);var dims=config.putObject("dimensions");dims.put("unit","mm");var params=dims.putObject("parameters");for(int i=0;i<dimensions.length;i+=2)params.put(dimensions[i],dimensions[i+1]);
        var stock=config.putObject("stock");stock.put("source","PROFILE");var stockRef=stock.putObject("profile");stockRef.put("code",material);stockRef.put("version",1);
        var sheetNode=config.putObject("sheet");sheetNode.put("source","PROFILE");sheetNode.put("orientation",orientation);var sheetRef=sheetNode.putObject("profile");sheetRef.put("code",sheet);sheetRef.put("version",1);return root;
    }

    private static tools.jackson.databind.JsonNode copyRequest(ObjectMapper mapper, UUID operationId, String name,
                                                                tools.jackson.databind.JsonNode configuration) {
        var request = mapper.createObjectNode();
        request.put("operationId", operationId.toString()); request.put("name", name);
        request.put("studioSchemaVersion", 1); request.put("derivationVersion", "PAPER-GEOMETRY-NET-1");
        request.set("configuration", configuration.deepCopy()); request.putNull("template");
        return request;
    }

    @Test void privateCopyCreatesIndependentDraftAndConcurrentExactReplayUsesOneAtomicResult() throws Exception {
        String url=required("MAKERVERSE_TEST_DATABASE_URL"),appPassword=required("MAKERVERSE_TEST_DATABASE_PASSWORD"),migrationPassword=required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        UUID owner=UUID.randomUUID(),foreign=UUID.randomUUID(),lineage=UUID.randomUUID(),epoch=UUID.randomUUID();
        UUID operationId=UUID.randomUUID();String deadline=DEADLINE.format(Instant.now().plusSeconds(240));
        var mapper=new ObjectMapper();var persistence=new PaperProjectPersistence(
                new org.springframework.jdbc.datasource.DriverManagerDataSource(url,"makerverse_app",appPassword),mapper,Duration.ofSeconds(10));
        try {
            prepareDisposableOwnerAndClock(url,migrationPassword,owner,foreign,lineage,epoch);
            var source=persistence.create(owner,UUID.randomUUID(),"copy source","PAPER",deadline,lineage,epoch);
            var saved=persistence.save(owner,source.projectId(),saveRequest(mapper,UUID.randomUUID(),"CUBE",
                    new String[]{"edge","35.0"},"PAPER_CARD_160","ISO_A4","PORTRAIT"),deadline,lineage,epoch);
            assertEquals(2,saved.version());
            var submitted=saveRequest(mapper,UUID.randomUUID(),"CUBOID",
                    new String[]{"width","80.0","depth","45.0","height","25.0"},
                    "PAPER_CARD_250","ISO_A3","LANDSCAPE").path("configuration");
            var request=copyRequest(mapper,operationId,"independent destination",submitted);
            var start=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(4);
            try {
                var futures=new ArrayList<java.util.concurrent.Future<PaperProjectPersistence.CreatedProject>>();
                for(int i=0;i<4;i++)futures.add(pool.submit(()->{assertTrue(start.await(5,TimeUnit.SECONDS));return persistence.copy(owner,source.projectId(),request,deadline,lineage,epoch);}));
                start.countDown();var results=new ArrayList<PaperProjectPersistence.CreatedProject>();
                for(var future:futures)results.add(future.get(30,TimeUnit.SECONDS));
                var destination=results.getFirst();
                assertNotEquals(source.projectId(),destination.projectId());assertNotEquals(source.revisionId(),destination.revisionId());
                assertEquals(1,destination.currentVersion());assertEquals("independent destination",destination.name());
                assertEquals("CUBOID",destination.configuration().path("modelFamily").asText());
                assertEquals("80",destination.configuration().path("dimensions").path("parameters").path("width").asText());
                assertEquals("PAPER_CARD_250",destination.profileSnapshots().get(0).path("code").asText());
                var canonical=PaperCanonicalizer.canonicalizeWireDraft(destination.configuration(),
                        PaperProjectPersistence.DERIVATION_VERSION,destination.profileSnapshots(),null);
                assertEquals(canonical.canonicalJson(),destination.canonicalSnapshot());
                assertEquals(canonical.fingerprint(),destination.fingerprint());
                assertEquals(2,persistence.get(owner,source.projectId()).orElseThrow().currentVersion(),"COPY leaves source head unchanged");
                for(var replay:results){assertEquals(destination.projectId(),replay.projectId());assertEquals(destination.revisionId(),replay.revisionId());}
                assertEquals(destination.projectId(),persistence.copy(owner,source.projectId(),request,deadline,lineage,epoch).projectId());
                var changed=copyRequest(mapper,operationId,"changed name",submitted);
                assertThrows(PaperProjectPersistence.OperationIdReusedException.class,
                        ()->persistence.copy(owner,source.projectId(),changed,deadline,lineage,epoch));
                assertThrows(PaperProjectPersistence.ProjectNotFoundException.class,
                        ()->persistence.copy(foreign,source.projectId(),request,deadline,lineage,epoch));
                var template=copyRequest(mapper,UUID.randomUUID(),"template is unavailable",submitted);
                ((tools.jackson.databind.node.ObjectNode)template).putObject("template").put("code","PAPER_CUBE_STARTER").put("version",1);
                assertThrows(IllegalArgumentException.class,()->persistence.copy(owner,source.projectId(),template,deadline,lineage,epoch));
                try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var statement=migration.createStatement()){
                    assertEquals(1,count(statement,"SELECT count(*) FROM project WHERE owner_user_id='"+owner+"' AND id='"+destination.projectId()+"'"));
                    assertEquals(1,count(statement,"SELECT count(*) FROM project_revision WHERE project_id='"+destination.projectId()+"'"));
                    assertEquals(1,count(statement,"SELECT count(*) FROM project_operation_receipt WHERE owner_user_id='"+owner+"' AND operation_kind='COPY' AND operation_id='"+operationId+"'"));
                    assertEquals(1,count(statement,"SELECT count(*) FROM mutation_recovery_record WHERE owner_user_id='"+owner+"' AND kind='COPY' AND operation_id='"+operationId+"' AND source_project_id='"+source.projectId()+"' AND state='COMMITTED' AND result_project_id='"+destination.projectId()+"' AND result_version=1 AND result_revision_id='"+destination.revisionId()+"'"));
                    assertEquals(1,count(statement,"SELECT count(*) FROM mutation_recovery_attempt a JOIN mutation_recovery_record i USING(intent_id) WHERE i.owner_user_id='"+owner+"' AND i.kind='COPY' AND i.operation_id='"+operationId+"' AND a.state='COMMITTED'"));
                    assertEquals(1,count(statement,"SELECT count(*) FROM paper_configuration WHERE revision_id='"+destination.revisionId()+"'"));
                    assertEquals(0,count(statement,"SELECT count(*) FROM project_operation_receipt WHERE owner_user_id='"+foreign+"' AND operation_kind='COPY'"));
                }
            } finally {pool.shutdownNow();}
        } finally {
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var statement=migration.createStatement()){
                statement.execute("UPDATE database_clock_watermark SET lifecycle_state='FENCED',lineage_id=NULL,authority_epoch=NULL,watermark_at=NULL,transition_id=NULL,provisioning_evidence_ref=NULL,initialized_at=NULL,updated_at=clock_timestamp() WHERE singleton");
                statement.execute("DELETE FROM project WHERE owner_user_id='"+owner+"'");
            }
        }
    }

    @Test void privateCopyReceiptFailureRollsBackDestinationAndInterruptedAdmissionClosesWithoutRetry() throws Exception {
        String url=required("MAKERVERSE_TEST_DATABASE_URL"),appPassword=required("MAKERVERSE_TEST_DATABASE_PASSWORD"),migrationPassword=required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        UUID owner=UUID.randomUUID(),foreign=UUID.randomUUID(),lineage=UUID.randomUUID(),epoch=UUID.randomUUID();
        UUID failedOperation=UUID.randomUUID(),interruptedOperation=UUID.randomUUID();
        String deadline=DEADLINE.format(Instant.now().plusSeconds(240));
        String trigger="fail_copy_receipt_"+failedOperation.toString().replace("-","");
        String function="fail_copy_receipt_fn_"+failedOperation.toString().replace("-","");
        var mapper=new ObjectMapper();var persistence=new PaperProjectPersistence(
                new org.springframework.jdbc.datasource.DriverManagerDataSource(url,"makerverse_app",appPassword),mapper,Duration.ofSeconds(10));
        try {
            prepareDisposableOwnerAndClock(url,migrationPassword,owner,foreign,lineage,epoch);
            var source=persistence.create(owner,UUID.randomUUID(),"copy failure source","PAPER",deadline,lineage,epoch);
            var configuration=saveRequest(mapper,UUID.randomUUID(),"CUBE",new String[]{"edge","22.0"},
                    "PAPER_CARD_160","ISO_A4","PORTRAIT").path("configuration");
            var failed=copyRequest(mapper,failedOperation,"rollback copy",configuration);
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var statement=migration.createStatement()){
                statement.execute("CREATE FUNCTION "+function+"() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN IF NEW.operation_id='"+failedOperation+"' THEN RAISE EXCEPTION 'injected COPY receipt failure' USING ERRCODE='23514'; END IF; RETURN NEW; END $$");
                statement.execute("CREATE TRIGGER "+trigger+" BEFORE INSERT ON project_operation_receipt FOR EACH ROW WHEN (NEW.operation_kind='COPY') EXECUTE FUNCTION "+function+"()");
            }
            assertThrows(RuntimeException.class,()->persistence.copy(owner,source.projectId(),failed,deadline,lineage,epoch));
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var statement=migration.createStatement()){
                assertEquals(1,count(statement,"SELECT count(*) FROM mutation_recovery_record WHERE owner_user_id='"+owner+"' AND kind='COPY' AND operation_id='"+failedOperation+"' AND state='CLOSED_NOT_COMMITTED'"));
                assertEquals(1,count(statement,"SELECT count(*) FROM mutation_recovery_attempt a JOIN mutation_recovery_record i USING(intent_id) WHERE i.owner_user_id='"+owner+"' AND i.kind='COPY' AND i.operation_id='"+failedOperation+"' AND a.state='NOT_COMMITTED'"));
                assertEquals(0,count(statement,"SELECT count(*) FROM project WHERE owner_user_id='"+owner+"' AND name='rollback copy'"));
                assertEquals(0,count(statement,"SELECT count(*) FROM project_operation_receipt WHERE owner_user_id='"+owner+"' AND operation_kind='COPY' AND operation_id='"+failedOperation+"'"));
                statement.execute("DROP TRIGGER "+trigger+" ON project_operation_receipt");statement.execute("DROP FUNCTION "+function+"()");
            }

            var interrupted=copyRequest(mapper,interruptedOperation,"interrupted copy",configuration);
            var prepared=persistence.prepareCopy(owner,source.projectId(),interrupted,deadline,lineage,epoch);
            assertEquals(PaperProjectPersistence.RecoveryState.PREPARED,prepared.state());
            simulateCommittedAdmission(url,migrationPassword,prepared.intentId(),interruptedOperation,owner);
            var recovered=persistence.reconcileCopy(owner,source.projectId(),interrupted,deadline,lineage,epoch);
            assertEquals(PaperProjectPersistence.RecoveryState.CLOSED_NOT_COMMITTED,recovered.state());
            assertEquals(1,recovered.attemptCount());
            assertThrows(PaperProjectPersistence.MutationIntentClosedException.class,
                    ()->persistence.copy(owner,source.projectId(),interrupted,deadline,lineage,epoch));
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var statement=migration.createStatement()){
                assertEquals(1,count(statement,"SELECT count(*) FROM mutation_recovery_attempt a JOIN mutation_recovery_record i USING(intent_id) WHERE i.owner_user_id='"+owner+"' AND i.kind='COPY' AND i.operation_id='"+interruptedOperation+"' AND a.state='NOT_COMMITTED'"));
                assertEquals(0,count(statement,"SELECT count(*) FROM project WHERE owner_user_id='"+owner+"' AND name='interrupted copy'"));
            }
        } finally {
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var statement=migration.createStatement()){
                statement.execute("DROP TRIGGER IF EXISTS "+trigger+" ON project_operation_receipt");statement.execute("DROP FUNCTION IF EXISTS "+function+"()");
                statement.execute("UPDATE database_clock_watermark SET lifecycle_state='FENCED',lineage_id=NULL,authority_epoch=NULL,watermark_at=NULL,transition_id=NULL,provisioning_evidence_ref=NULL,initialized_at=NULL,updated_at=clock_timestamp() WHERE singleton");
                statement.execute("DELETE FROM project WHERE owner_user_id='"+owner+"'");
            }
        }
    }

    @Test void interruptedSaveAdmissionReconcilesToConfirmedNoncommit()throws Exception{
        String url=required("MAKERVERSE_TEST_DATABASE_URL"),appPassword=required("MAKERVERSE_TEST_DATABASE_PASSWORD"),migrationPassword=required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        UUID owner=UUID.randomUUID(),foreign=UUID.randomUUID(),lineage=UUID.randomUUID(),epoch=UUID.randomUUID();String deadline=DEADLINE.format(Instant.now().plusSeconds(240));var mapper=new ObjectMapper();var persistence=new PaperProjectPersistence(new org.springframework.jdbc.datasource.DriverManagerDataSource(url,"makerverse_app",appPassword),mapper,Duration.ofSeconds(10));
        try{prepareDisposableOwnerAndClock(url,migrationPassword,owner,foreign,lineage,epoch);var project=persistence.create(owner,UUID.randomUUID(),"reconcile save","PAPER",deadline,lineage,epoch);UUID requestId=UUID.randomUUID();var body=saveRequest(mapper,requestId,"CUBE",new String[]{"edge","10.0"},"PAPER_CARD_160","ISO_A4","PORTRAIT");
            assertEquals(PaperProjectPersistence.RecoveryState.PREPARED,persistence.prepareSave(owner,project.projectId(),body,deadline,lineage,epoch).state());
            UUID intent=markSaveAttemptInProgress(url,migrationPassword,owner,project.projectId(),requestId);
            var recovered=persistence.reconcileSave(owner,project.projectId(),body,deadline,lineage,epoch);assertEquals(PaperProjectPersistence.RecoveryState.CLOSED_NOT_COMMITTED,recovered.state());assertEquals(1,recovered.attemptCount());assertEquals(1,persistence.get(owner,project.projectId()).orElseThrow().currentVersion());
            try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var q=migration.prepareStatement("SELECT i.state,a.state FROM mutation_recovery_record i JOIN mutation_recovery_attempt a USING(intent_id) WHERE i.intent_id=?")){q.setObject(1,intent);try(var r=q.executeQuery()){assertTrue(r.next());assertEquals("CLOSED_NOT_COMMITTED",r.getString(1));assertEquals("NOT_COMMITTED",r.getString(2));}}
        }finally{try(var migration=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var s=migration.createStatement()){s.execute("UPDATE database_clock_watermark SET lifecycle_state='FENCED',lineage_id=NULL,authority_epoch=NULL,watermark_at=NULL,transition_id=NULL,provisioning_evidence_ref=NULL,initialized_at=NULL,updated_at=clock_timestamp() WHERE singleton");s.execute("DELETE FROM project WHERE owner_user_id='"+owner+"'");}}
    }

    @Test void unavailableApprovedProfileVersionIsRejectedWithoutAppendingARevision()throws Exception{
        String url=required("MAKERVERSE_TEST_DATABASE_URL"),appPassword=required("MAKERVERSE_TEST_DATABASE_PASSWORD"),migrationPassword=required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        UUID owner=UUID.randomUUID(),foreign=UUID.randomUUID(),lineage=UUID.randomUUID(),epoch=UUID.randomUUID();
        String deadline=DEADLINE.format(Instant.now().plusSeconds(240));var mapper=new ObjectMapper();
        var persistence=new PaperProjectPersistence(new org.springframework.jdbc.datasource.DriverManagerDataSource(url,"makerverse_app",appPassword),mapper,Duration.ofSeconds(10));
        try{
            prepareDisposableOwnerAndClock(url,migrationPassword,owner,foreign,lineage,epoch);
            var project=persistence.create(owner,UUID.randomUUID(),"missing profile version","PAPER",deadline,lineage,epoch);
            var request=mapper.readTree("""
                    {"requestId":"%s","expectedVersion":1,"studioSchemaVersion":1,"derivationVersion":"PAPER-GEOMETRY-NET-1",
                     "configuration":{"studio":"PAPER","stock":{"source":"PROFILE","profile":{"code":"PAPER_CARD_160","version":2}}}}
                    """.formatted(UUID.randomUUID()));
            assertThrows(IllegalArgumentException.class,()->persistence.save(owner,project.projectId(),request,deadline,lineage,epoch));
            assertEquals(1,persistence.get(owner,project.projectId()).orElseThrow().currentVersion());
            try(var c=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var s=c.createStatement()){
                assertEquals(1,count(s,"SELECT count(*) FROM project_revision WHERE project_id='"+project.projectId()+"'"));
                assertEquals(0,count(s,"SELECT count(*) FROM paper_configuration pc JOIN project_revision r ON r.id=pc.revision_id WHERE r.project_id='"+project.projectId()+"' AND r.version=2"));
            }
        }finally{try(var c=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var s=c.createStatement()){
            s.execute("UPDATE database_clock_watermark SET lifecycle_state='FENCED',lineage_id=NULL,authority_epoch=NULL,watermark_at=NULL,transition_id=NULL,provisioning_evidence_ref=NULL,initialized_at=NULL,updated_at=clock_timestamp() WHERE singleton");
            s.execute("DELETE FROM project WHERE owner_user_id='"+owner+"'");
        }}
    }

    @Test void committedSaveWithLostCommitAcknowledgementReconcilesAndReplaysExactly()throws Exception{
        String url=required("MAKERVERSE_TEST_DATABASE_URL"),appPassword=required("MAKERVERSE_TEST_DATABASE_PASSWORD"),migrationPassword=required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        UUID owner=UUID.randomUUID(),foreign=UUID.randomUUID(),lineage=UUID.randomUUID(),epoch=UUID.randomUUID();
        String deadline=DEADLINE.format(Instant.now().plusSeconds(240));var mapper=new ObjectMapper();
        var base=new org.springframework.jdbc.datasource.DriverManagerDataSource(url,"makerverse_app",appPassword);
        var normal=new PaperProjectPersistence(base,mapper,Duration.ofSeconds(10));
        var ackLoss=new CommitAckLossDataSource(base);var persistence=new PaperProjectPersistence(ackLoss,mapper,Duration.ofSeconds(10));
        try{
            prepareDisposableOwnerAndClock(url,migrationPassword,owner,foreign,lineage,epoch);
            var project=normal.create(owner,UUID.randomUUID(),"lost SAVE acknowledgement","PAPER",deadline,lineage,epoch);
            UUID requestId=UUID.randomUUID();var body=saveRequest(mapper,requestId,"CUBE",new String[]{"edge","25.0"},"PAPER_CARD_160","ISO_A4","PORTRAIT");
            assertThrows(com.makerverse.platform.persistence.DatabaseClockWatermark.OutcomeUnknownException.class,
                    ()->persistence.save(owner,project.projectId(),body,deadline,lineage,epoch));
            assertTrue(ackLoss.lostAcknowledgement(),"the wrapper must throw only after PostgreSQL commit returns successfully");
            var reconciled=persistence.reconcileSave(owner,project.projectId(),body,deadline,lineage,epoch);
            assertEquals(PaperProjectPersistence.RecoveryState.COMMITTED,reconciled.state());
            assertEquals(2L,reconciled.resultVersion());assertEquals(2L,reconciled.revision().version());
            var replay=persistence.save(owner,project.projectId(),body,deadline,lineage,epoch);
            assertTrue(replay.replayed());assertEquals(reconciled.resultRevisionId(),replay.revisionId());
            assertEquals(2,persistence.get(owner,project.projectId()).orElseThrow().currentVersion());
            try(var c=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var s=c.createStatement()){
                assertEquals(2,count(s,"SELECT count(*) FROM project_revision WHERE project_id='"+project.projectId()+"'"));
                assertEquals(1,count(s,"SELECT count(*) FROM idempotency_record WHERE user_id='"+owner+"' AND request_id='"+requestId+"'"));
                assertEquals(1,count(s,"SELECT count(*) FROM mutation_recovery_record WHERE owner_user_id='"+owner+"' AND request_id='"+requestId+"' AND state='COMMITTED'"));
            }
        }finally{
            try(var c=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var s=c.createStatement()){
                s.execute("UPDATE database_clock_watermark SET lifecycle_state='FENCED',lineage_id=NULL,authority_epoch=NULL,watermark_at=NULL,transition_id=NULL,provisioning_evidence_ref=NULL,initialized_at=NULL,updated_at=clock_timestamp() WHERE singleton");
                s.execute("DELETE FROM project WHERE owner_user_id='"+owner+"'");
            }
        }
    }

    private static final class CommitAckLossDataSource extends org.springframework.jdbc.datasource.AbstractDataSource{
        private final org.springframework.jdbc.datasource.DriverManagerDataSource delegate;
        private final AtomicBoolean injected=new AtomicBoolean();
        private CommitAckLossDataSource(org.springframework.jdbc.datasource.DriverManagerDataSource delegate){this.delegate=delegate;}
        @Override public java.sql.Connection getConnection()throws SQLException{return wrap(delegate.getConnection());}
        @Override public java.sql.Connection getConnection(String username,String password)throws SQLException{return wrap(delegate.getConnection(username,password));}
        private java.sql.Connection wrap(java.sql.Connection connection){
            var commits=new AtomicInteger();
            return (java.sql.Connection)Proxy.newProxyInstance(java.sql.Connection.class.getClassLoader(),new Class<?>[]{java.sql.Connection.class},(proxy,method,args)->{
                try{
                    Object result=method.invoke(connection,args);
                    if(method.getName().equals("commit")&&commits.incrementAndGet()==3&&injected.compareAndSet(false,true))
                        throw new SQLException("simulated lost commit acknowledgement after durable commit");
                    return result;
                }catch(InvocationTargetException failure){throw failure.getCause();}
            });
        }
        boolean lostAcknowledgement(){return injected.get();}
    }

    private static UUID markSaveAttemptInProgress(String url,String password,UUID owner,UUID project,UUID requestId)throws Exception{
        UUID delivery=UUID.randomUUID();try(var c=DriverManager.getConnection(url,"makerverse_migrator",password)){c.setAutoCommit(false);UUID intent;
            try(var q=c.prepareStatement("SELECT intent_id FROM mutation_recovery_record WHERE owner_user_id=? AND project_id=? AND request_id=?")){q.setObject(1,owner);q.setObject(2,project);q.setObject(3,requestId);try(var r=q.executeQuery()){if(!r.next())throw new IllegalStateException("SAVE intent missing");intent=r.getObject(1,UUID.class);}}
            try(var a=c.prepareStatement("INSERT INTO mutation_recovery_attempt(intent_id,attempt_number,delivery_request_id,request_hash,state,started_at,state_changed_at) SELECT intent_id,1,?,request_hash,'IN_PROGRESS',clock_timestamp(),clock_timestamp() FROM mutation_recovery_record WHERE intent_id=?")){a.setObject(1,delivery);a.setObject(2,intent);assertEquals(1,a.executeUpdate());}
            try(var u=c.prepareStatement("UPDATE mutation_recovery_record SET state='IN_PROGRESS',attempt_count=1,state_changed_at=clock_timestamp() WHERE intent_id=? AND state='PREPARED'")){u.setObject(1,intent);assertEquals(1,u.executeUpdate());}c.commit();return intent;
        }
    }

    @Test void distinctConcurrentSavesAgainstOneHeadAppendExactlyOneRevision()throws Exception{
        String url=required("MAKERVERSE_TEST_DATABASE_URL"),appPassword=required("MAKERVERSE_TEST_DATABASE_PASSWORD"),migrationPassword=required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");UUID owner=UUID.randomUUID(),foreign=UUID.randomUUID(),lineage=UUID.randomUUID(),epoch=UUID.randomUUID();String deadline=DEADLINE.format(Instant.now().plusSeconds(240));var mapper=new ObjectMapper();var persistence=new PaperProjectPersistence(new org.springframework.jdbc.datasource.DriverManagerDataSource(url,"makerverse_app",appPassword),mapper,Duration.ofSeconds(10));
        try{prepareDisposableOwnerAndClock(url,migrationPassword,owner,foreign,lineage,epoch);var project=persistence.create(owner,UUID.randomUUID(),"concurrent save","PAPER",deadline,lineage,epoch);var start=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);
            var first=saveRequest(mapper,UUID.randomUUID(),"CUBE",new String[]{"edge","20.0"},"PAPER_CARD_160","ISO_A4","PORTRAIT");var second=saveRequest(mapper,UUID.randomUUID(),"CUBE",new String[]{"edge","30.0"},"PAPER_CARD_250","ISO_A3","LANDSCAPE");
            var f1=pool.submit(()->{assertTrue(start.await(5,TimeUnit.SECONDS));try{return persistence.save(owner,project.projectId(),first,deadline,lineage,epoch);}catch(RuntimeException e){return e;}});var f2=pool.submit(()->{assertTrue(start.await(5,TimeUnit.SECONDS));try{return persistence.save(owner,project.projectId(),second,deadline,lineage,epoch);}catch(RuntimeException e){return e;}});start.countDown();Object a=f1.get(30,TimeUnit.SECONDS),b=f2.get(30,TimeUnit.SECONDS);pool.shutdown();int successes=(a instanceof PaperProjectPersistence.SavedRevision?1:0)+(b instanceof PaperProjectPersistence.SavedRevision?1:0);int conflicts=(a instanceof PaperProjectPersistence.ExpectedVersionConflictException?1:0)+(b instanceof PaperProjectPersistence.ExpectedVersionConflictException?1:0);assertEquals(1,successes);assertEquals(1,conflicts);assertEquals(2,persistence.get(owner,project.projectId()).orElseThrow().currentVersion());
        }finally{try(var c=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var s=c.createStatement()){s.execute("UPDATE database_clock_watermark SET lifecycle_state='FENCED',lineage_id=NULL,authority_epoch=NULL,watermark_at=NULL,transition_id=NULL,provisioning_evidence_ref=NULL,initialized_at=NULL,updated_at=clock_timestamp() WHERE singleton");s.execute("DELETE FROM project WHERE owner_user_id='"+owner+"'");}}
    }

    @Test void receiptWriteFailureRollsBackRevisionHeadAndSubtypeAndClosesAttempt()throws Exception{
        String url=required("MAKERVERSE_TEST_DATABASE_URL"),appPassword=required("MAKERVERSE_TEST_DATABASE_PASSWORD"),migrationPassword=required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        UUID owner=UUID.randomUUID(),foreign=UUID.randomUUID(),lineage=UUID.randomUUID(),epoch=UUID.randomUUID();String deadline=DEADLINE.format(Instant.now().plusSeconds(240));var mapper=new ObjectMapper();var persistence=new PaperProjectPersistence(new org.springframework.jdbc.datasource.DriverManagerDataSource(url,"makerverse_app",appPassword),mapper,Duration.ofSeconds(10));String suffix=UUID.randomUUID().toString().replace("-","");String fn="fail_save_receipt_"+suffix,tr="fail_save_receipt_tr_"+suffix;
        try{prepareDisposableOwnerAndClock(url,migrationPassword,owner,foreign,lineage,epoch);var project=persistence.create(owner,UUID.randomUUID(),"rollback save","PAPER",deadline,lineage,epoch);UUID requestId=UUID.randomUUID();var body=saveRequest(mapper,requestId,"CUBE",new String[]{"edge","20.0"},"PAPER_CARD_160","ISO_A3","LANDSCAPE");
            try(var c=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var s=c.createStatement()){s.execute("CREATE FUNCTION "+fn+"() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN RAISE EXCEPTION 'test SAVE receipt boundary'; END $$");s.execute("CREATE TRIGGER "+tr+" BEFORE INSERT ON idempotency_record FOR EACH ROW EXECUTE FUNCTION "+fn+"()");}
            assertThrows(RuntimeException.class,()->persistence.save(owner,project.projectId(),body,deadline,lineage,epoch));
            try(var c=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var s=c.createStatement()){
                assertEquals(1,count(s,"SELECT current_version FROM project WHERE id='"+project.projectId()+"'"));assertEquals(1,count(s,"SELECT count(*) FROM project_revision WHERE project_id='"+project.projectId()+"'"));assertEquals(0,count(s,"SELECT count(*) FROM idempotency_record WHERE user_id='"+owner+"' AND request_id='"+requestId+"'"));
                assertEquals(1,count(s,"SELECT count(*) FROM mutation_recovery_record WHERE owner_user_id='"+owner+"' AND kind='SAVE' AND request_id='"+requestId+"' AND state='CLOSED_NOT_COMMITTED'"));assertEquals(1,count(s,"SELECT count(*) FROM mutation_recovery_attempt a JOIN mutation_recovery_record i USING(intent_id) WHERE i.owner_user_id='"+owner+"' AND i.request_id='"+requestId+"' AND a.state='NOT_COMMITTED'"));
                s.execute("DROP TRIGGER "+tr+" ON idempotency_record");s.execute("DROP FUNCTION "+fn+"()");s.execute("UPDATE database_clock_watermark SET lifecycle_state='FENCED',lineage_id=NULL,authority_epoch=NULL,watermark_at=NULL,transition_id=NULL,provisioning_evidence_ref=NULL,initialized_at=NULL,updated_at=clock_timestamp() WHERE singleton");s.execute("DELETE FROM project WHERE owner_user_id='"+owner+"'");
            }
        }finally{try(var c=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var s=c.createStatement()){s.execute("DROP TRIGGER IF EXISTS "+tr+" ON idempotency_record");s.execute("DROP FUNCTION IF EXISTS "+fn+"()");s.execute("UPDATE database_clock_watermark SET lifecycle_state='FENCED',lineage_id=NULL,authority_epoch=NULL,watermark_at=NULL,transition_id=NULL,provisioning_evidence_ref=NULL,initialized_at=NULL,updated_at=clock_timestamp() WHERE singleton");s.execute("DELETE FROM project WHERE owner_user_id='"+owner+"'");}}
    }

    @Test void subtypeWriteFailureRollsBackRevisionAndHead()throws Exception{
        String url=required("MAKERVERSE_TEST_DATABASE_URL"),appPassword=required("MAKERVERSE_TEST_DATABASE_PASSWORD"),migrationPassword=required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");UUID owner=UUID.randomUUID(),foreign=UUID.randomUUID(),lineage=UUID.randomUUID(),epoch=UUID.randomUUID();String deadline=DEADLINE.format(Instant.now().plusSeconds(240));var mapper=new ObjectMapper();var persistence=new PaperProjectPersistence(new org.springframework.jdbc.datasource.DriverManagerDataSource(url,"makerverse_app",appPassword),mapper,Duration.ofSeconds(10));String suffix=UUID.randomUUID().toString().replace("-","");String fn="fail_save_subtype_"+suffix,tr="fail_save_subtype_tr_"+suffix;
        try{prepareDisposableOwnerAndClock(url,migrationPassword,owner,foreign,lineage,epoch);var project=persistence.create(owner,UUID.randomUUID(),"subtype rollback","PAPER",deadline,lineage,epoch);UUID requestId=UUID.randomUUID();var body=saveRequest(mapper,requestId,"CUBE",new String[]{"edge","20.0"},"PAPER_CARD_160","ISO_A4","PORTRAIT");
            try(var c=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var s=c.createStatement()){s.execute("CREATE FUNCTION "+fn+"() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN RAISE EXCEPTION 'test Paper subtype boundary'; END $$");s.execute("CREATE TRIGGER "+tr+" BEFORE INSERT ON paper_configuration FOR EACH ROW EXECUTE FUNCTION "+fn+"()");}
            assertThrows(RuntimeException.class,()->persistence.save(owner,project.projectId(),body,deadline,lineage,epoch));
            try(var c=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var s=c.createStatement()){assertEquals(1,count(s,"SELECT current_version FROM project WHERE id='"+project.projectId()+"'"));assertEquals(1,count(s,"SELECT count(*) FROM project_revision WHERE project_id='"+project.projectId()+"'"));assertEquals(0,count(s,"SELECT count(*) FROM paper_configuration pc JOIN project_revision r ON r.id=pc.revision_id WHERE r.project_id='"+project.projectId()+"' AND r.version=2"));assertEquals(1,count(s,"SELECT count(*) FROM mutation_recovery_record WHERE owner_user_id='"+owner+"' AND request_id='"+requestId+"' AND state='CLOSED_NOT_COMMITTED'"));s.execute("DROP TRIGGER "+tr+" ON paper_configuration");s.execute("DROP FUNCTION "+fn+"()");s.execute("UPDATE database_clock_watermark SET lifecycle_state='FENCED',lineage_id=NULL,authority_epoch=NULL,watermark_at=NULL,transition_id=NULL,provisioning_evidence_ref=NULL,initialized_at=NULL,updated_at=clock_timestamp() WHERE singleton");s.execute("DELETE FROM project WHERE owner_user_id='"+owner+"'");}
        }finally{try(var c=DriverManager.getConnection(url,"makerverse_migrator",migrationPassword);var s=c.createStatement()){s.execute("DROP TRIGGER IF EXISTS "+tr+" ON paper_configuration");s.execute("DROP FUNCTION IF EXISTS "+fn+"()");}}
    }

    @Test
    void saveAppendsExactCanonicalRevisionAndReplaysBeforeExpectedVersion() throws Exception {
        String url = required("MAKERVERSE_TEST_DATABASE_URL");
        String appPassword = required("MAKERVERSE_TEST_DATABASE_PASSWORD");
        String migrationPassword = required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        UUID owner = UUID.randomUUID(), foreignOwner = UUID.randomUUID();
        UUID lineage = UUID.randomUUID(), epoch = UUID.randomUUID();
        UUID operationId = UUID.randomUUID(), requestId = UUID.randomUUID();
        String deadline = DEADLINE.format(Instant.now().plusSeconds(240));
        var mapper = new ObjectMapper();
        var dataSource = new org.springframework.jdbc.datasource.DriverManagerDataSource(url, "makerverse_app", appPassword);
        var persistence = new PaperProjectPersistence(dataSource, mapper, Duration.ofSeconds(10));
        try {
            prepareDisposableOwnerAndClock(url, migrationPassword, owner, foreignOwner, lineage, epoch);
            var created = persistence.create(owner, operationId, "SAVE fixture", "PAPER", deadline, lineage, epoch);
            var body = mapper.readTree("""
                    {"requestId":"%s","expectedVersion":1,"studioSchemaVersion":1,
                     "derivationVersion":"PAPER-GEOMETRY-NET-1","configuration":{
                       "studio":"PAPER","modelFamily":"CUBOID","dimensions":{"unit":"mm",
                         "parameters":{"width":"100.0","depth":"60.0","height":"30.0"}},
                       "stock":{"source":"PROFILE","profile":{"code":"PAPER_CARD_160","version":1}},
                       "sheet":{"source":"PROFILE","profile":{"code":"ISO_A4","version":1}},"copies":2}}
                    """.formatted(requestId));

            var start=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);var f1=pool.submit(()->{assertTrue(start.await(5,TimeUnit.SECONDS));return persistence.save(owner,created.projectId(),body,deadline,lineage,epoch);});var f2=pool.submit(()->{assertTrue(start.await(5,TimeUnit.SECONDS));return persistence.save(owner,created.projectId(),body,deadline,lineage,epoch);});start.countDown();var result1=f1.get(20,TimeUnit.SECONDS);var result2=f2.get(20,TimeUnit.SECONDS);pool.shutdown();
            var saved=result1.replayed()?result2:result1;assertEquals(false,saved.replayed());assertEquals(saved.revisionId(),result1.revisionId());assertEquals(saved.revisionId(),result2.revisionId());assertTrue(result1.replayed()!=result2.replayed());
            assertEquals(2, saved.version());
            assertEquals(false, saved.replayed());
            assertEquals("sha256:", saved.fingerprint().substring(0, 7));
            assertEquals("100", saved.configuration().path("dimensions").path("parameters").path("width").asText());
            assertEquals(2, saved.profileSnapshots().size());
            assertEquals("MATERIAL", saved.profileSnapshots().get(0).path("kind").asText());
            assertEquals("PAPER_CARD_160", saved.profileSnapshots().get(0).path("code").asText());
            assertEquals("SHEET", saved.profileSnapshots().get(1).path("kind").asText());
            assertEquals("ISO_A4", saved.profileSnapshots().get(1).path("code").asText());
            var replay = persistence.save(owner, created.projectId(), body, deadline, lineage, epoch);
            assertEquals(saved.revisionId(), replay.revisionId());
            assertEquals(saved.fingerprint(), replay.fingerprint());
            assertTrue(replay.replayed(), "exact live replay must precede the now-stale expectedVersion check");
            var changed=body.deepCopy();((tools.jackson.databind.node.ObjectNode)changed.path("configuration").path("dimensions").path("parameters")).put("width","101.0");
            assertThrows(PaperProjectPersistence.IdempotencyKeyReusedException.class,()->persistence.save(owner,created.projectId(),changed,deadline,lineage,epoch));
            var stale=body.deepCopy();((tools.jackson.databind.node.ObjectNode)stale).put("requestId",UUID.randomUUID().toString());
            assertThrows(PaperProjectPersistence.ExpectedVersionConflictException.class,()->persistence.save(owner,created.projectId(),stale,deadline,lineage,epoch));
            var recovery=persistence.reconcileSave(owner,created.projectId(),body,deadline,lineage,epoch);assertEquals(PaperProjectPersistence.RecoveryState.COMMITTED,recovery.state());assertEquals(saved.revisionId(),recovery.resultRevisionId());
            assertTrue(persistence.get(owner, created.projectId()).isPresent());
            assertTrue(persistence.get(foreignOwner, created.projectId()).isEmpty());
            assertThrows(PaperProjectPersistence.ProjectNotFoundException.class,
                    () -> persistence.save(foreignOwner, created.projectId(), body, deadline, lineage, epoch));

            try (var migration = DriverManager.getConnection(url, "makerverse_migrator", migrationPassword);
                 var statement = migration.createStatement()) {
                statement.execute("WITH t AS (SELECT clock_timestamp() AS n) INSERT INTO idempotency_record(id,user_id,route_key,request_id,request_hash,request_encoding_version,resource_id,result_version,result_revision_id,created_at,expires_at) SELECT gen_random_uuid(),'"+owner+"','PUT /projects/"+created.projectId()+"/configuration',gen_random_uuid(),decode(repeat('ab',32),'hex'),1,'"+created.projectId()+"',"+saved.version()+",'"+saved.revisionId()+"',n-INTERVAL '25 hours',n-INTERVAL '1 hour' FROM t CROSS JOIN generate_series(1,2)");
                // A slow row operation can exceed the guard's 100 ms watermark
                // freshness window. Run after the existing guard, without disabling it.
                String slow = "slow_receipt_" + UUID.randomUUID().toString().replace("-", "");
                String sequence = slow + "_seq";
                statement.execute("CREATE SEQUENCE " + sequence);
                statement.execute("GRANT USAGE ON SEQUENCE " + sequence + " TO makerverse_app");
                statement.execute("CREATE FUNCTION " + slow + "() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN "
                        + "IF OLD.user_id='" + owner + "'::uuid THEN "
                        + "IF nextval('" + sequence + "')=1 THEN RAISE EXCEPTION 'live SAVE idempotency receipt cannot be deleted' USING ERRCODE='55000'; END IF; "
                        + "PERFORM pg_sleep(0.15); END IF; RETURN OLD; END; $$");
                try {
                    statement.execute("CREATE TRIGGER zzz_" + slow + " BEFORE DELETE ON idempotency_record FOR EACH ROW EXECUTE FUNCTION " + slow + "()");
                    assertTrue(persistence.cleanupExpiredSaveReceipts(lineage,epoch,500)>=2);
                    assertEquals(0,count(statement,"SELECT count(*) FROM idempotency_record WHERE user_id='"+owner
                            +"' AND resource_id='"+created.projectId()+"' AND request_hash=decode(repeat('ab',32),'hex')"));
                    assertTrue(count(statement,"SELECT last_value FROM " + sequence)>=3,"guard rejection was retried and both rows processed");
                } finally {
                    statement.execute("DROP TRIGGER IF EXISTS zzz_" + slow + " ON idempotency_record");
                    statement.execute("DROP FUNCTION " + slow + "()");
                    statement.execute("DROP SEQUENCE " + sequence);
                }
                assertEquals(2, count(statement, "SELECT count(*) FROM project_revision WHERE project_id='" + created.projectId() + "'"));
                assertEquals(1, count(statement, "SELECT count(*) FROM idempotency_record WHERE user_id='" + owner
                        + "' AND request_id='" + requestId + "'"));
                assertEquals(1, count(statement, "SELECT count(*) FROM mutation_recovery_record WHERE owner_user_id='" + owner
                        + "' AND kind='SAVE' AND request_id='" + requestId + "' AND state='COMMITTED'"));
                assertEquals(1, count(statement, "SELECT count(*) FROM mutation_recovery_attempt a JOIN mutation_recovery_record i"
                        + " USING(intent_id) WHERE i.owner_user_id='" + owner + "' AND i.kind='SAVE' AND i.request_id='"
                        + requestId + "' AND a.state='COMMITTED'"));
                assertEquals(5, count(statement, "SELECT (SELECT count(*) FROM paper_stock_profile) + (SELECT count(*) FROM paper_sheet_profile)"));
            }
        } finally {
            try (var migration = DriverManager.getConnection(url, "makerverse_migrator", migrationPassword);
                 var statement = migration.createStatement()) {
                statement.execute("UPDATE database_clock_watermark SET lifecycle_state='FENCED', lineage_id=NULL,"
                        + " authority_epoch=NULL, watermark_at=NULL, transition_id=NULL, provisioning_evidence_ref=NULL,"
                        + " initialized_at=NULL, updated_at=clock_timestamp() WHERE singleton");
                statement.execute("DELETE FROM project WHERE owner_user_id='" + owner + "'");
            }
        }
    }

    @Test
    void createIsAtomicOwnerScopedCanonicalAndIdempotentlyReconcilable() throws Exception {
        String url = required("MAKERVERSE_TEST_DATABASE_URL");
        String appPassword = required("MAKERVERSE_TEST_DATABASE_PASSWORD");
        String migrationPassword = required("MAKERVERSE_TEST_MIGRATOR_PASSWORD");
        UUID owner = UUID.randomUUID();
        UUID foreignOwner = UUID.randomUUID();
        UUID lineage = UUID.randomUUID();
        UUID epoch = UUID.randomUUID();
        UUID operationId = UUID.randomUUID();
        UUID failedOperationId = UUID.randomUUID();
        String notAfter = DEADLINE.format(Instant.now().plusSeconds(240));
        UUID failedProjectId = UUID.randomUUID();
        String triggerName = "fail_paper_receipt_" + failedOperationId.toString().replace("-", "");
        String functionName = "fail_paper_receipt_fn_" + failedOperationId.toString().replace("-", "");
        var dataSource = new org.springframework.jdbc.datasource.DriverManagerDataSource(url, "makerverse_app", appPassword);
        var persistence = new PaperProjectPersistence(dataSource, new ObjectMapper(), Duration.ofSeconds(10));
        try {
            prepareDisposableOwnerAndClock(url, migrationPassword, owner, foreignOwner, lineage, epoch);

            try (var connection = dataSource.getConnection(); var statement = connection.createStatement();
                 var result = statement.executeQuery("""
                         SELECT has_table_privilege(current_user, 'public.project_operation_receipt', 'SELECT'),
                                has_table_privilege(current_user, 'public.project_operation_receipt', 'INSERT'),
                                has_table_privilege(current_user, 'public.project_operation_receipt', 'UPDATE'),
                                has_table_privilege(current_user, 'public.project_operation_receipt', 'DELETE')
                         """)) {
                assertTrue(result.next());
                assertTrue(result.getBoolean(1), "runtime role must read immutable CREATE receipts");
                assertTrue(result.getBoolean(2), "runtime role must insert CREATE receipts");
                assertFalse(result.getBoolean(3), "runtime role must not update immutable CREATE receipts");
                assertFalse(result.getBoolean(4), "runtime role must not delete immutable CREATE receipts");
            }

            var results = new ArrayList<PaperProjectPersistence.CreatedProject>();
            var start = new CountDownLatch(1);
            try (var pool = Executors.newFixedThreadPool(6)) {
                var futures = new ArrayList<java.util.concurrent.Future<PaperProjectPersistence.CreatedProject>>();
                for (int i = 0; i < 6; i++) {
                    futures.add(pool.submit(() -> {
                        assertTrue(start.await(5, TimeUnit.SECONDS));
                        return persistence.create(owner, operationId, "Untitled Paper", "PAPER", notAfter, lineage, epoch);
                    }));
                }
                start.countDown();
                for (var future : futures) results.add(future.get(20, TimeUnit.SECONDS));
            }
            assertEquals(6, results.size());
            UUID projectId = results.getFirst().projectId();
            UUID revisionId = results.getFirst().revisionId();
            for (var result : results) {
                assertEquals(projectId, result.projectId(), "same logical operation must reconcile to one project");
                assertEquals(revisionId, result.revisionId());
                assertEquals(1, result.currentVersion());
                assertEquals("{\"studio\":\"PAPER\"}", result.configuration().toString());
                assertEquals(1, result.studioSchemaVersion());
                assertEquals("PAPER-GEOMETRY-NET-1", result.derivationVersion());
                assertEquals("MAKERVERSE-CONFIG-CANON-1", result.canonicalProfile());
                assertTrue(result.fingerprint().startsWith("sha256:"));
            }
            var replayed = persistence.create(owner, operationId, "Untitled Paper", "PAPER", notAfter, lineage, epoch);
            var original = results.getFirst();
            assertTrue(replayed.replayed(), "a retry after a lost response must be identified as a replay");
            assertEquals(original.projectId(), replayed.projectId());
            assertEquals(original.revisionId(), replayed.revisionId());
            assertEquals(original.studio(), replayed.studio());
            assertEquals(original.name(), replayed.name());
            assertEquals(original.createdAt(), replayed.createdAt());
            assertEquals(original.updatedAt(), replayed.updatedAt());
            assertEquals(original.metadataVersion(), replayed.metadataVersion());
            assertEquals(original.currentVersion(), replayed.currentVersion());
            assertEquals(original.revisionCreatedAt(), replayed.revisionCreatedAt());
            assertEquals(original.studioSchemaVersion(), replayed.studioSchemaVersion());
            assertEquals(original.derivationVersion(), replayed.derivationVersion());
            assertEquals(original.canonicalProfile(), replayed.canonicalProfile());
            assertEquals(original.configuration(), replayed.configuration());
            assertEquals(original.profileSnapshots(), replayed.profileSnapshots());
            assertEquals(original.canonicalSnapshot(), replayed.canonicalSnapshot());
            assertEquals(original.fingerprint(), replayed.fingerprint());
            assertEquals(original.layoutAssessment(), replayed.layoutAssessment());
            var reconciled = persistence.reconcileCreate(owner, operationId, "Untitled Paper", "PAPER", notAfter, lineage, epoch);
            assertEquals(PaperProjectPersistence.RecoveryState.COMMITTED, reconciled.state());
            assertEquals(projectId, reconciled.resultProjectId());
            assertEquals(revisionId, reconciled.resultRevisionId());
            assertEquals(1, reconciled.resultVersion());
            assertEquals(projectId, reconciled.project().projectId());
            assertEquals(revisionId, reconciled.project().revisionId());
            assertTrue(reconciled.stateChangedAt() != null, "the returned committed projection includes the persisted transition time");
            assertEquals(1, reconciled.attemptCount(), "duplicate delivery must not create another attempt");
            try (var migration = DriverManager.getConnection(url, "makerverse_migrator", migrationPassword);
                 var statement = migration.createStatement()) {
                var resultMutation = assertThrows(java.sql.SQLException.class, () -> statement.execute(
                        "UPDATE mutation_recovery_record SET result_project_id='" + UUID.randomUUID() + "'"
                                + " WHERE owner_user_id='" + owner + "' AND operation_id='" + operationId + "'"));
                assertEquals("55000", resultMutation.getSQLState(), "committed result projection is immutable");
                var finishMutation = assertThrows(java.sql.SQLException.class, () -> statement.execute(
                        "UPDATE mutation_recovery_attempt SET finished_at=finished_at + INTERVAL '1 second'"
                                + " WHERE intent_id=(SELECT intent_id FROM mutation_recovery_record WHERE owner_user_id='"
                                + owner + "' AND operation_id='" + operationId + "') AND attempt_number=1"));
                assertEquals("55000", finishMutation.getSQLState(), "terminal attempt evidence is immutable");
            }
            assertTrue(persistence.reconcileCreate(foreignOwner, operationId, "Untitled Paper", "PAPER", notAfter, lineage, epoch)
                    == null, "a foreign owner must not discover an intent");
            UUID secondOperationId = UUID.randomUUID();
            var secondProject = persistence.create(owner, secondOperationId, "Second Paper", "PAPER", notAfter, lineage, epoch);
            setReceiptProject(url, migrationPassword, owner, operationId, secondProject.projectId());
            assertThrows(PaperProjectPersistence.RecoveryIntegrityException.class,
                    () -> persistence.create(owner, operationId, "Untitled Paper", "PAPER", notAfter, lineage, epoch),
                    "a receipt redirected to another same-owner project must fail integrity verification");
            assertThrows(PaperProjectPersistence.RecoveryIntegrityException.class,
                    () -> persistence.reconcileCreate(owner, operationId, "Untitled Paper", "PAPER", notAfter, lineage, epoch));
            setReceiptProject(url, migrationPassword, owner, operationId, projectId);
            try (var migration = DriverManager.getConnection(url, "makerverse_migrator", migrationPassword);
                 var statement = migration.createStatement()) {
                assertEquals(1, count(statement, "SELECT count(*) FROM mutation_recovery_record WHERE owner_user_id='"
                        + owner + "' AND operation_id='" + operationId + "' AND state='COMMITTED'"));
                assertEquals(1, count(statement, "SELECT count(*) FROM mutation_recovery_attempt WHERE intent_id=(SELECT intent_id"
                        + " FROM mutation_recovery_record WHERE owner_user_id='" + owner + "' AND operation_id='" + operationId
                        + "') AND state='COMMITTED'"));
            }
            assertTrue(persistence.get(owner, projectId).isPresent());
            assertTrue(persistence.get(foreignOwner, projectId).isEmpty(),
                    "foreign project ID must have the same result as an absent project");
            assertThrows(PaperProjectPersistence.OperationIdReusedException.class,
                    () -> persistence.create(owner, operationId, "Changed name", "PAPER", notAfter, lineage, epoch));
            assertThrows(IllegalArgumentException.class,
                    () -> persistence.create(owner, UUID.randomUUID(), "Book", "BOOK", notAfter, lineage, epoch));

            // Force a failure at the final receipt write and prove all prior aggregate writes roll back.
            try (var migration = DriverManager.getConnection(url, "makerverse_migrator", migrationPassword);
                 var statement = migration.createStatement()) {
                statement.execute("CREATE FUNCTION " + functionName + "() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN "
                        + "IF NEW.operation_id='" + failedOperationId + "' THEN RAISE EXCEPTION 'injected receipt boundary failure'; END IF; "
                        + "RETURN NEW; END $$");
                statement.execute("CREATE TRIGGER " + triggerName
                        + " BEFORE INSERT ON project_operation_receipt FOR EACH ROW EXECUTE FUNCTION " + functionName + "()");
            }
            assertThrows(RuntimeException.class, () -> persistence.create(owner, failedOperationId, "Rollback", "PAPER", notAfter, lineage, epoch));
            assertThrows(PaperProjectPersistence.MutationIntentClosedException.class,
                    () -> persistence.create(owner, failedOperationId, "Rollback", "PAPER", notAfter, lineage, epoch),
                    "a proven noncommit closes the intent and cannot be re-executed");
            try (var migration = DriverManager.getConnection(url, "makerverse_migrator", migrationPassword);
                 var statement = migration.createStatement()) {
                statement.execute("DROP TRIGGER " + triggerName + " ON project_operation_receipt");
                statement.execute("DROP FUNCTION " + functionName + "()");
                assertEquals(0, count(statement, "SELECT count(*) FROM project WHERE owner_user_id='" + owner
                        + "' AND name='Rollback'"));
                assertEquals(0, count(statement, "SELECT count(*) FROM project_operation_receipt WHERE owner_user_id='" + owner
                        + "' AND operation_id='" + failedOperationId + "'"));
                assertEquals(0, count(statement, "SELECT count(*) FROM project_revision r JOIN project p ON p.id=r.project_id"
                        + " WHERE p.owner_user_id='" + owner + "' AND p.name='Rollback'"));
                assertEquals(0, count(statement, "SELECT count(*) FROM paper_configuration pc JOIN project_revision r ON r.id=pc.revision_id"
                        + " JOIN project p ON p.id=r.project_id WHERE p.owner_user_id='" + owner + "' AND p.name='Rollback'"));
                assertEquals(1, count(statement, "SELECT count(*) FROM mutation_recovery_record WHERE owner_user_id='"
                        + owner + "' AND operation_id='" + failedOperationId + "' AND state='CLOSED_NOT_COMMITTED'"));
                assertEquals(1, count(statement, "SELECT count(*) FROM mutation_recovery_attempt a JOIN mutation_recovery_record i"
                        + " USING(intent_id) WHERE i.owner_user_id='" + owner + "' AND i.operation_id='" + failedOperationId
                        + "' AND a.state='NOT_COMMITTED'"));
            }

            UUID preparedId = UUID.randomUUID();
            String preparedDeadline = DEADLINE.format(Instant.now().plusSeconds(240));
            assertEquals(PaperProjectPersistence.RecoveryState.PREPARED,
                    persistence.prepareCreate(owner, preparedId, "Prepared", "PAPER", preparedDeadline, lineage, epoch).state());
            assertEquals(PaperProjectPersistence.RecoveryState.PREPARED,
                    persistence.reconcileCreate(owner, preparedId, "Prepared", "PAPER", preparedDeadline, lineage, epoch).state());
            assertThrows(PaperProjectPersistence.OperationIdReusedException.class,
                    () -> persistence.prepareCreate(owner, preparedId, "Changed", "PAPER", preparedDeadline, lineage, epoch));

            UUID expiringId = UUID.randomUUID();
            String expiringDeadline = DEADLINE.format(Instant.now().plusSeconds(2));
            persistence.prepareCreate(owner, expiringId, "Expiring", "PAPER", expiringDeadline, lineage, epoch);
            Thread.sleep(2_200);
            var expiredPrepared = persistence.reconcileCreate(owner, expiringId, "Expiring", "PAPER",
                    expiringDeadline, lineage, epoch);
            assertEquals(PaperProjectPersistence.RecoveryState.CLOSED_NOT_COMMITTED, expiredPrepared.state());
            assertEquals(0, expiredPrepared.attemptCount(), "an expired PREPARED intent closes without an execution attempt");

            UUID interruptedId = UUID.randomUUID();
            String interruptedDeadline = DEADLINE.format(Instant.now().plusSeconds(240));
            var interrupted = persistence.prepareCreate(owner, interruptedId, "Interrupted", "PAPER", interruptedDeadline, lineage, epoch);
            simulateCommittedAdmission(url, migrationPassword, interrupted.intentId(), interruptedId, owner);
            var interruptedOutcome = persistence.reconcileCreate(owner, interruptedId, "Interrupted", "PAPER",
                    interruptedDeadline, lineage, epoch);
            assertEquals(PaperProjectPersistence.RecoveryState.CLOSED_NOT_COMMITTED, interruptedOutcome.state(),
                    "after reacquiring the shared writer fence, an absent receipt proves the interrupted attempt did not commit");
            assertEquals(1, interruptedOutcome.attemptCount());
            assertThrows(PaperProjectPersistence.MutationIntentClosedException.class,
                    () -> persistence.create(owner, interruptedId, "Interrupted", "PAPER", interruptedDeadline, lineage, epoch));

            UUID unknownId = UUID.randomUUID();
            String unknownDeadline = DEADLINE.format(Instant.now().plusSeconds(240));
            var unknown = persistence.prepareCreate(owner, unknownId, "Uncertain", "PAPER", unknownDeadline, lineage, epoch);
            simulateCommittedAdmission(url, migrationPassword, unknown.intentId(), unknownId, owner);
            insertMismatchedReceipt(url, migrationPassword, owner, unknownId, secondProject.projectId());
            var unresolved = persistence.reconcileCreate(owner, unknownId, "Uncertain", "PAPER",
                    unknownDeadline, lineage, epoch);
            assertEquals(PaperProjectPersistence.RecoveryState.OUTCOME_UNKNOWN, unresolved.state());
            assertTrue(unresolved.stateChangedAt() != null, "the returned unknown projection includes the persisted transition time");
            assertEquals(1, unresolved.attemptCount());
            assertThrows(PaperProjectPersistence.RecoveryIntegrityException.class,
                    () -> persistence.create(owner, unknownId, "Uncertain", "PAPER", unknownDeadline, lineage, epoch),
                    "a conflicting receipt must not admit a second attempt or claim a committed result");
            try (var migration = DriverManager.getConnection(url, "makerverse_migrator", migrationPassword);
                 var statement = migration.createStatement()) {
                assertEquals(1, count(statement, "SELECT count(*) FROM mutation_recovery_attempt a JOIN mutation_recovery_record i"
                        + " USING(intent_id) WHERE i.owner_user_id='" + owner + "' AND i.operation_id='" + unknownId
                        + "' AND a.state='OUTCOME_UNKNOWN'"));
                assertEquals(0, count(statement, "SELECT count(*) FROM project WHERE owner_user_id='" + owner
                        + "' AND name='Uncertain'"));
            }

            UUID splitReceiptId = UUID.randomUUID();
            String splitReceiptDeadline = DEADLINE.format(Instant.now().plusSeconds(240));
            var splitReceipt = persistence.prepareCreate(owner, splitReceiptId, "Split receipt", "PAPER",
                    splitReceiptDeadline, lineage, epoch);
            simulateCommittedAdmission(url, migrationPassword, splitReceipt.intentId(), splitReceiptId, owner);
            insertMatchingReceipt(url, migrationPassword, owner, splitReceiptId, secondProject.projectId());
            assertThrows(PaperProjectPersistence.RecoveryIntegrityException.class,
                    () -> persistence.reconcileCreate(owner, splitReceiptId, "Split receipt", "PAPER",
                            splitReceiptDeadline, lineage, epoch),
                    "a receipt without the atomically committed intent result is contradictory evidence");
            assertThrows(PaperProjectPersistence.RecoveryIntegrityException.class,
                    () -> persistence.create(owner, splitReceiptId, "Split receipt", "PAPER",
                            splitReceiptDeadline, lineage, epoch));
            try (var migration = DriverManager.getConnection(url, "makerverse_migrator", migrationPassword);
                 var statement = migration.createStatement()) {
                assertEquals(1, count(statement, "SELECT count(*) FROM mutation_recovery_record WHERE owner_user_id='"
                        + owner + "' AND operation_id='" + splitReceiptId + "' AND state='IN_PROGRESS'"));
                assertEquals(1, count(statement, "SELECT count(*) FROM mutation_recovery_attempt a JOIN mutation_recovery_record i"
                        + " USING(intent_id) WHERE i.owner_user_id='" + owner + "' AND i.operation_id='" + splitReceiptId
                        + "' AND a.state='IN_PROGRESS'"));
            }
        } finally {
            try (var migration = DriverManager.getConnection(url, "makerverse_migrator", migrationPassword);
                 var statement = migration.createStatement()) {
                // The watermark is shared by all tests in this disposable database. Reset it
                // before best-effort cleanup so an append-only evidence constraint cannot
                // leave later watermark tests observing this test's provisioned lineage.
                statement.execute("UPDATE database_clock_watermark SET lifecycle_state='FENCED', lineage_id=NULL,"
                        + " authority_epoch=NULL, watermark_at=NULL, transition_id=NULL, provisioning_evidence_ref=NULL,"
                        + " initialized_at=NULL, updated_at=clock_timestamp() WHERE singleton");
                statement.execute("DROP TRIGGER IF EXISTS " + triggerName + " ON project_operation_receipt");
                statement.execute("DROP FUNCTION IF EXISTS " + functionName + "()");
                // V8 recovery records and attempts are intentionally append-only evidence.
                // Their owner rows therefore remain until the E2E runner disposes this database.
                statement.execute("DELETE FROM project_operation_receipt WHERE owner_user_id='" + owner + "'");
                statement.execute("DELETE FROM project WHERE owner_user_id='" + owner + "'");
            }
        }
    }

    private static void prepareDisposableOwnerAndClock(String url, String migratorPassword, UUID owner,
                                                         UUID foreignOwner, UUID lineage, UUID epoch) throws Exception {
        try (var migration = DriverManager.getConnection(url, "makerverse_migrator", migratorPassword);
             var insert = migration.prepareStatement("""
                     INSERT INTO app_user(id,email_normalized,registration_status,email_verified_at,
                       registration_expires_at,password_hash,credential_version,created_at,updated_at,password_changed_at)
                     VALUES (?,?,'ACTIVE',?,NULL,'synthetic-test-hash',1,?,?,?)
                     """)) {
            Instant now = Instant.now();
            insert.setObject(1, owner); insert.setString(2, owner + "@example.test");
            insert.setTimestamp(3, Timestamp.from(now)); insert.setTimestamp(4, Timestamp.from(now));
            insert.setTimestamp(5, Timestamp.from(now)); insert.setTimestamp(6, Timestamp.from(now)); insert.addBatch();
            insert.setObject(1, foreignOwner); insert.setString(2, foreignOwner + "@example.test");
            insert.setTimestamp(3, Timestamp.from(now)); insert.setTimestamp(4, Timestamp.from(now));
            insert.setTimestamp(5, Timestamp.from(now)); insert.setTimestamp(6, Timestamp.from(now)); insert.addBatch();
            assertEquals(2, insert.executeBatch().length);
        }
        try (var migration = DriverManager.getConnection(url, "makerverse_migrator", migratorPassword);
             var update = migration.prepareStatement("""
                     UPDATE database_clock_watermark SET lifecycle_state='ACTIVE',lineage_id=?,authority_epoch=?,
                       watermark_at=clock_timestamp(),transition_id=?,provisioning_evidence_ref=?,
                       initialized_at=clock_timestamp(),updated_at=clock_timestamp()
                     WHERE singleton AND lifecycle_state='FENCED'
                     """)) {
            update.setObject(1, lineage); update.setObject(2, epoch); update.setObject(3, UUID.randomUUID());
            update.setString(4, "test-only disposable database lineage");
            assertEquals(1, update.executeUpdate(), "only the disposable E2E database is provisioned");
        }
    }

    /** Simulates a process stop after the durable admission commit and before business SQL begins. */
    private static void simulateCommittedAdmission(String url, String migratorPassword, UUID intentId,
                                                  UUID operationId, UUID owner) throws Exception {
        UUID deliveryId = UUID.randomUUID();
        try (var migration = DriverManager.getConnection(url, "makerverse_migrator", migratorPassword)) {
            migration.setAutoCommit(false);
            try (var insert = migration.prepareStatement("""
                    INSERT INTO mutation_recovery_attempt(intent_id,attempt_number,delivery_request_id,request_hash,
                      state,started_at,state_changed_at)
                    SELECT intent_id,1,?,request_hash,'IN_PROGRESS',clock_timestamp(),clock_timestamp()
                      FROM mutation_recovery_record WHERE intent_id=? AND owner_user_id=? AND operation_id=?
                    """)) {
                insert.setObject(1, deliveryId); insert.setObject(2, intentId); insert.setObject(3, owner);
                insert.setObject(4, operationId); assertEquals(1, insert.executeUpdate());
            }
            try (var update = migration.prepareStatement("""
                    UPDATE mutation_recovery_record SET state='IN_PROGRESS',attempt_count=1,
                      state_changed_at=clock_timestamp() WHERE intent_id=? AND state='PREPARED'
                    """)) {
                update.setObject(1, intentId); assertEquals(1, update.executeUpdate());
            }
            migration.commit();
        }
    }

    private static void setReceiptProject(String url, String migratorPassword, UUID owner,
                                          UUID operationId, UUID projectId) throws Exception {
        try (var migration = DriverManager.getConnection(url, "makerverse_migrator", migratorPassword);
             var update = migration.prepareStatement("""
                     UPDATE project_operation_receipt SET result_project_id=?
                      WHERE owner_user_id=? AND operation_kind='CREATE' AND operation_id=?
                     """)) {
            update.setObject(1, projectId); update.setObject(2, owner); update.setObject(3, operationId);
            assertEquals(1, update.executeUpdate());
        }
    }

    private static void insertMismatchedReceipt(String url, String migratorPassword, UUID owner,
                                                UUID operationId, UUID resultProjectId) throws Exception {
        try (var migration = DriverManager.getConnection(url, "makerverse_migrator", migratorPassword);
             var insert = migration.prepareStatement("""
                     INSERT INTO project_operation_receipt(id,owner_user_id,operation_kind,operation_id,
                       request_hash,result_project_id,created_at)
                     VALUES (?,?,'CREATE',?,decode(repeat('00',32),'hex'),?,clock_timestamp())
                     """)) {
            insert.setObject(1, UUID.randomUUID()); insert.setObject(2, owner);
            insert.setObject(3, operationId); insert.setObject(4, resultProjectId);
            assertEquals(1, insert.executeUpdate());
        }
    }

    private static void insertMatchingReceipt(String url, String migratorPassword, UUID owner,
                                              UUID operationId, UUID resultProjectId) throws Exception {
        try (var migration = DriverManager.getConnection(url, "makerverse_migrator", migratorPassword);
             var insert = migration.prepareStatement("""
                     INSERT INTO project_operation_receipt(id,owner_user_id,operation_kind,operation_id,
                       request_hash,result_project_id,created_at)
                     SELECT ?,owner_user_id,'CREATE',operation_id,request_hash,?,clock_timestamp()
                       FROM mutation_recovery_record WHERE owner_user_id=? AND operation_id=?
                     """)) {
            insert.setObject(1, UUID.randomUUID()); insert.setObject(2, resultProjectId);
            insert.setObject(3, owner); insert.setObject(4, operationId);
            assertEquals(1, insert.executeUpdate());
        }
    }

    private static int count(java.sql.Statement statement, String sql) throws Exception {
        try (var result = statement.executeQuery(sql)) { result.next(); return result.getInt(1); }
    }

    private static String required(String key) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) throw new IllegalStateException("missing test environment variable " + key);
        return value;
    }
}

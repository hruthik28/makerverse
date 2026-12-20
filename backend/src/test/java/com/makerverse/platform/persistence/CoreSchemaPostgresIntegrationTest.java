package com.makerverse.platform.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named = "MAKERVERSE_TEST_DATABASE_URL", matches = ".+")
class CoreSchemaPostgresIntegrationTest {
    @Test
    void migratedCoreSchemaIsAvailableToRestrictedRuntimeRole() throws Exception {
        String url = System.getenv("MAKERVERSE_TEST_DATABASE_URL");
        String username = System.getenv("MAKERVERSE_TEST_DATABASE_USER");
        String password = System.getenv("MAKERVERSE_TEST_DATABASE_PASSWORD");
        try (var connection = DriverManager.getConnection(url, username, password);
             var statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            try (ResultSet result = statement.executeQuery("""
                    SELECT count(*) FROM information_schema.tables
                    WHERE table_schema = 'public'
                      AND table_name IN ('app_user', 'project', 'project_revision', 'auth_session',
                                         'pre_auth_session', 'rate_limit_bucket', 'password_reset_token',
                                         'email_verification_token', 'auth_email_outbox', 'paper_stock_profile',
                                         'paper_sheet_profile', 'paper_configuration', 'project_operation_receipt','idempotency_record',
                                         'database_clock_watermark', 'mutation_recovery_record', 'mutation_recovery_attempt',
                                         'brick_catalogue_release', 'brick_configuration', 'book_configuration')
                    """)) {
                result.next();
                int visibleTableCount = result.getInt(1);
                try (ResultSet names = statement.executeQuery("""
                        SELECT table_name FROM information_schema.tables
                        WHERE table_schema = 'public'
                          AND table_name IN ('app_user', 'project', 'project_revision', 'auth_session',
                                             'pre_auth_session', 'rate_limit_bucket', 'password_reset_token',
                                             'email_verification_token', 'auth_email_outbox', 'paper_stock_profile',
                                             'paper_sheet_profile', 'paper_configuration', 'project_operation_receipt','idempotency_record',
                                             'database_clock_watermark', 'mutation_recovery_record', 'mutation_recovery_attempt',
                                             'brick_catalogue_release', 'brick_configuration', 'book_configuration')
                        ORDER BY table_name
                        """)) {
                    var visibleTables = new java.util.ArrayList<String>();
                    while (names.next()) visibleTables.add(names.getString(1));
                    assertEquals(20, visibleTableCount, "runtime-visible expected tables: " + visibleTables);
                }
            }
            try (ResultSet result = statement.executeQuery(
                    "SELECT to_regclass('public.flyway_schema_history') IS NOT NULL")) {
                result.next();
                assertTrue(result.getBoolean(1), "migration history table must exist");
            }
            try (ResultSet result = statement.executeQuery(
                    "SELECT has_schema_privilege(current_user, 'public', 'CREATE')")) {
                result.next();
                assertFalse(result.getBoolean(1));
            }
            try (ResultSet result = statement.executeQuery("""
                    SELECT has_database_privilege(current_user, current_database(), 'CREATE'),
                           has_database_privilege(current_user, current_database(), 'TEMP'),
                           has_schema_privilege(current_user, 'public', 'USAGE')
                    """)) {
                result.next();
                assertFalse(result.getBoolean(1));
                assertFalse(result.getBoolean(2));
                assertTrue(result.getBoolean(3));
            }
            try (ResultSet result = statement.executeQuery("""
                    SELECT has_table_privilege(current_user, 'public.brick_catalogue_release', 'SELECT'),
                           has_table_privilege(current_user, 'public.brick_catalogue_release', 'INSERT'),
                           has_table_privilege(current_user, 'public.brick_catalogue_release', 'UPDATE'),
                           has_table_privilege(current_user, 'public.brick_catalogue_release', 'DELETE'),
                           has_table_privilege(current_user, 'public.brick_configuration', 'SELECT'),
                           has_table_privilege(current_user, 'public.brick_configuration', 'INSERT'),
                           has_table_privilege(current_user, 'public.brick_configuration', 'UPDATE'),
                           has_table_privilege(current_user, 'public.brick_configuration', 'DELETE'),
                           NOT EXISTS (SELECT 1 FROM pg_class c CROSS JOIN LATERAL
                               aclexplode(coalesce(c.relacl, acldefault('r', c.relowner))) a
                               WHERE c.oid='public.brick_catalogue_release'::regclass AND a.grantee=0),
                           NOT EXISTS (SELECT 1 FROM pg_class c CROSS JOIN LATERAL
                               aclexplode(coalesce(c.relacl, acldefault('r', c.relowner))) a
                               WHERE c.oid='public.brick_configuration'::regclass AND a.grantee=0)
                    """)) {
                result.next();
                assertTrue(result.getBoolean(1)); assertFalse(result.getBoolean(2));
                assertFalse(result.getBoolean(3)); assertFalse(result.getBoolean(4));
                assertTrue(result.getBoolean(5)); assertTrue(result.getBoolean(6));
                assertFalse(result.getBoolean(7)); assertFalse(result.getBoolean(8));
                assertTrue(result.getBoolean(9), "PUBLIC must have no ACL entry for Brick catalogue releases");
                assertTrue(result.getBoolean(10), "PUBLIC must have no ACL entry for Brick configurations");
            }
            try (ResultSet result = statement.executeQuery("""
                    SELECT has_table_privilege(current_user, 'public.book_configuration', 'SELECT'),
                           has_table_privilege(current_user, 'public.book_configuration', 'INSERT'),
                           has_table_privilege(current_user, 'public.book_configuration', 'UPDATE'),
                           has_table_privilege(current_user, 'public.book_configuration', 'DELETE'),
                           NOT EXISTS (SELECT 1 FROM pg_class c CROSS JOIN LATERAL
                               aclexplode(coalesce(c.relacl, acldefault('r',c.relowner))) a
                               WHERE c.oid='public.book_configuration'::regclass AND a.grantee=0)
                    """)) {
                result.next();
                assertTrue(result.getBoolean(1)); assertTrue(result.getBoolean(2));
                assertFalse(result.getBoolean(3)); assertFalse(result.getBoolean(4)); assertTrue(result.getBoolean(5));
            }
            try (ResultSet result = statement.executeQuery("""
                    SELECT has_table_privilege(current_user, 'public.flyway_schema_history', 'SELECT'),
                           has_table_privilege(current_user, 'public.flyway_schema_history', 'INSERT'),
                           has_table_privilege(current_user, 'public.flyway_schema_history', 'UPDATE'),
                           has_table_privilege(current_user, 'public.flyway_schema_history', 'DELETE'),
                           has_table_privilege(current_user, 'public.project_revision', 'SELECT'),
                           has_table_privilege(current_user, 'public.project_revision', 'INSERT'),
                           has_table_privilege(current_user, 'public.project_revision', 'UPDATE'),
                           has_table_privilege(current_user, 'public.project_revision', 'DELETE'),
                           has_table_privilege(current_user, 'public.project', 'UPDATE'),
                           has_table_privilege(current_user, 'public.project', 'DELETE'),
                           has_table_privilege(current_user, 'public.app_user', 'UPDATE'),
                           has_table_privilege(current_user, 'public.app_user', 'DELETE'),
                           has_table_privilege(current_user, 'public.paper_configuration', 'SELECT'),
                           has_table_privilege(current_user, 'public.paper_configuration', 'INSERT'),
                           has_table_privilege(current_user, 'public.paper_configuration', 'UPDATE'),
                           has_table_privilege(current_user, 'public.paper_configuration', 'DELETE'),
                           has_table_privilege(current_user, 'public.paper_stock_profile', 'SELECT'),
                           has_table_privilege(current_user, 'public.paper_sheet_profile', 'SELECT'),
                           has_table_privilege(current_user, 'public.project_operation_receipt', 'SELECT'),
                           has_table_privilege(current_user, 'public.project_operation_receipt', 'INSERT'),
                           has_table_privilege(current_user, 'public.project_operation_receipt', 'UPDATE'),
                           has_table_privilege(current_user, 'public.project_operation_receipt', 'DELETE'),
                           has_table_privilege(current_user, 'public.database_clock_watermark', 'SELECT'),
                           has_table_privilege(current_user, 'public.database_clock_watermark', 'UPDATE'),
                           has_function_privilege(current_user,
                             'public.advance_database_clock_watermark(uuid,uuid)', 'EXECUTE'),
                           has_function_privilege(current_user,
                             'public.permanently_delete_owned_project(uuid,uuid,bigint,boolean)', 'EXECUTE'),
                           has_function_privilege(current_user,
                             'public.cleanup_expired_project_operation_receipts(integer)', 'EXECUTE'),
                           has_function_privilege(current_user,
                             'public.cleanup_expired_project_revisions(timestamp with time zone,integer)', 'EXECUTE'),
                           has_function_privilege(current_user,
                             'public.enforce_project_revision_cap(timestamp with time zone,integer,uuid)', 'EXECUTE'),
                           NOT EXISTS (
                             SELECT 1 FROM pg_proc p JOIN pg_namespace n ON n.oid=p.pronamespace,
                               LATERAL aclexplode(COALESCE(p.proacl, acldefault('f', p.proowner))) a
                            WHERE n.nspname='public' AND p.proname IN ('advance_database_clock_watermark',
                              'guard_mutation_recovery_record','guard_mutation_recovery_attempt',
                              'check_mutation_recovery_attempt_count','permanently_delete_owned_project',
                              'cleanup_expired_project_operation_receipts','cleanup_expired_project_revisions',
                              'enforce_project_revision_cap','prune_project_revisions_core')
                               AND a.grantee=0 AND a.privilege_type='EXECUTE')
                    """)) {
                result.next();
                for (int index = 1; index <= 4; index++) {
                    assertFalse(result.getBoolean(index), "application role must not access Flyway history");
                }
                assertTrue(result.getBoolean(5), "application role must read revisions");
                assertTrue(result.getBoolean(6), "application role must append revisions");
                assertFalse(result.getBoolean(7), "application role must not update immutable revisions");
                assertFalse(result.getBoolean(8), "application role must not delete immutable revisions");
                assertTrue(result.getBoolean(9), "application role must update project metadata/state");
                assertFalse(result.getBoolean(10), "application role must not delete projects through an unused table grant");
                assertTrue(result.getBoolean(11), "application role must update account state");
                assertTrue(result.getBoolean(12), "application role must remove expired pending accounts");
                assertTrue(result.getBoolean(13), "application role must read Paper configuration");
                assertTrue(result.getBoolean(14), "application role must insert immutable Paper configuration");
                assertFalse(result.getBoolean(15), "application role must not update immutable Paper configuration");
                assertFalse(result.getBoolean(16), "application role must not delete immutable Paper configuration");
                assertTrue(result.getBoolean(17), "application role must read stock profiles");
                assertTrue(result.getBoolean(18), "application role must read sheet profiles");
                assertTrue(result.getBoolean(19), "application role must read operation receipts");
                assertTrue(result.getBoolean(20), "application role must insert operation receipts");
                assertFalse(result.getBoolean(21), "application role must not update operation receipts");
                assertFalse(result.getBoolean(22), "application role must not delete operation receipts");
                assertTrue(result.getBoolean(23), "runtime role must read watermark state");
                assertFalse(result.getBoolean(24), "runtime role must not write watermark rows directly");
                assertTrue(result.getBoolean(25), "runtime role must advance watermark through guarded function");
                assertTrue(result.getBoolean(26), "runtime role may delete an owned project only through the guarded function");
                assertTrue(result.getBoolean(27), "runtime role may clean expired receipts only through the bounded function");
                assertTrue(result.getBoolean(28), "runtime role may clean expired revisions only through the bounded function");
                assertTrue(result.getBoolean(29), "runtime role may enforce the revision cap through the bounded function");
                assertTrue(result.getBoolean(30), "PUBLIC must not execute privileged database functions");
            }
            try (ResultSet result = statement.executeQuery("""
                    SELECT to_regprocedure('public.allocate_cursor_nonce(text,bytea)') IS NOT NULL,
                           has_function_privilege(current_user, 'public.allocate_cursor_nonce(text,bytea)', 'EXECUTE'),
                           has_table_privilege(current_user, 'public.cursor_nonce_key_prefix', 'SELECT'),
                           has_table_privilege(current_user, 'public.cursor_nonce_key_prefix', 'INSERT'),
                           has_sequence_privilege(current_user, 'public.cursor_nonce_counter_seq', 'USAGE'),
                           NOT EXISTS (SELECT 1 FROM pg_proc p JOIN pg_namespace n ON n.oid=p.pronamespace,
                               LATERAL aclexplode(COALESCE(p.proacl, acldefault('f', p.proowner))) a
                             WHERE n.nspname='public' AND p.proname='allocate_cursor_nonce'
                               AND a.grantee=0 AND a.privilege_type='EXECUTE')
                    """)) {
                result.next();
                assertTrue(result.getBoolean(1), "V17 must install the cursor nonce allocator");
                assertTrue(result.getBoolean(2), "runtime must allocate nonces through the guarded function");
                assertFalse(result.getBoolean(3), "runtime must not read nonce prefixes directly");
                assertFalse(result.getBoolean(4), "runtime must not insert nonce prefixes directly");
                assertFalse(result.getBoolean(5), "runtime must not access the nonce sequence directly");
                assertTrue(result.getBoolean(6), "PUBLIC must not execute the nonce allocator");
            }
            verifyVerificationStateConstraints(connection);
            verifyProjectOwnershipConstraints(connection);
            verifyPaperPersistenceSchema(connection);
            verifyPaperSaveSchema(connection);
            verifyMutationRecoverySchema(connection);
            verifyIdentitySchemaAndPrivileges(connection);
            verifyRuntimeReceiptRead(connection);
            verifyDeniedRuntimeOperations(connection);
            connection.rollback();
        }
    }

    private static void verifyPaperSaveSchema(java.sql.Connection connection)throws Exception{
        try(var s=connection.createStatement();var r=s.executeQuery("SELECT to_regclass('public.idempotency_record') IS NOT NULL,has_table_privilege(current_user,'public.idempotency_record','SELECT'),has_table_privilege(current_user,'public.idempotency_record','INSERT'),has_table_privilege(current_user,'public.idempotency_record','UPDATE'),has_table_privilege(current_user,'public.idempotency_record','DELETE'),has_table_privilege(current_user,'public.paper_stock_profile','UPDATE'),has_table_privilege(current_user,'public.paper_sheet_profile','UPDATE'),EXISTS(SELECT 1 FROM pg_trigger WHERE tgname='paper_save_idempotency_record_guard' AND NOT tgisinternal),EXISTS(SELECT 1 FROM pg_trigger WHERE tgname='paper_stock_profile_immutable' AND NOT tgisinternal),EXISTS(SELECT 1 FROM pg_trigger WHERE tgname='paper_sheet_profile_immutable' AND NOT tgisinternal),(SELECT count(*) FROM paper_stock_profile),(SELECT count(*) FROM paper_sheet_profile),(SELECT thickness IS NULL AND thickness_unit IS NULL FROM paper_stock_profile WHERE profile_code='PAPER_OFFICE_80' AND profile_version=1),(SELECT gsm=80 FROM paper_stock_profile WHERE profile_code='PAPER_OFFICE_80' AND profile_version=1),(SELECT pg_get_userbyid(relowner)='makerverse_migrator' FROM pg_class WHERE oid='public.idempotency_record'::regclass),(SELECT count(*) FROM information_schema.tables WHERE table_schema='public' AND table_name IN ('app_user','project','project_revision','auth_session','pre_auth_session','rate_limit_bucket','password_reset_token','email_verification_token','auth_email_outbox','paper_stock_profile','paper_sheet_profile','paper_configuration','project_operation_receipt','idempotency_record','database_clock_watermark','mutation_recovery_record','mutation_recovery_attempt'))")){
            assertTrue(r.next());for(int i:new int[]{1,2,3,5,8,9,10,13,14,15})assertTrue(r.getBoolean(i),"SAVE receipt/profile migration invariant missing at "+i);
            for(int i:new int[]{4,6,7})assertFalse(r.getBoolean(i),"runtime role must not mutate immutable SAVE/profile rows");
            assertEquals(3,r.getInt(11));assertEquals(2,r.getInt(12));
            assertEquals(17,r.getInt(16),"the runtime role must see all 17 approved tables");
        }
    }

    private static void verifyMutationRecoverySchema(java.sql.Connection connection) throws Exception {
        try (var statement = connection.createStatement();
             var result = statement.executeQuery("""
                     SELECT to_regclass('public.mutation_recovery_record') IS NOT NULL,
                            to_regclass('public.mutation_recovery_attempt') IS NOT NULL,
                            EXISTS (SELECT 1 FROM pg_trigger WHERE tgname='mutation_recovery_record_guard' AND NOT tgisinternal),
                            EXISTS (SELECT 1 FROM pg_trigger WHERE tgname='mutation_recovery_attempt_guard' AND NOT tgisinternal),
                            has_table_privilege(current_user,'public.mutation_recovery_record','SELECT'),
                            has_table_privilege(current_user,'public.mutation_recovery_record','INSERT'),
                            has_table_privilege(current_user,'public.mutation_recovery_record','UPDATE'),
                            has_table_privilege(current_user,'public.mutation_recovery_record','DELETE'),
                            has_table_privilege(current_user,'public.mutation_recovery_attempt','SELECT'),
                            has_table_privilege(current_user,'public.mutation_recovery_attempt','INSERT'),
                            has_table_privilege(current_user,'public.mutation_recovery_attempt','UPDATE'),
                            has_table_privilege(current_user,'public.mutation_recovery_attempt','DELETE'),
                            EXISTS (SELECT 1 FROM pg_trigger WHERE tgname='mutation_recovery_record_attempt_count_consistency'
                                    AND NOT tgisinternal),
                            EXISTS (SELECT 1 FROM pg_trigger WHERE tgname='mutation_recovery_attempt_count_consistency'
                                    AND NOT tgisinternal)
                     """)) {
            assertTrue(result.next());
            for (int index = 1; index <= 7; index++)
                assertTrue(result.getBoolean(index), "recovery schema or expected runtime grant missing at column " + index);
            assertFalse(result.getBoolean(8), "runtime role must not delete intent evidence");
            for (int index = 9; index <= 11; index++)
                assertTrue(result.getBoolean(index), "recovery attempt runtime grant missing at column " + index);
            assertFalse(result.getBoolean(12), "runtime role must not delete attempt evidence");
            assertTrue(result.getBoolean(13), "intent attempt-count consistency must be checked at commit");
            assertTrue(result.getBoolean(14), "attempt insert/update count consistency must be checked at commit");
        }
    }

    private static void verifyPaperPersistenceSchema(java.sql.Connection connection) throws Exception {
        try (var statement = connection.createStatement();
             var result = statement.executeQuery("""
                     SELECT to_regclass('public.paper_stock_profile') IS NOT NULL,
                            to_regclass('public.paper_sheet_profile') IS NOT NULL,
                            to_regclass('public.paper_configuration') IS NOT NULL,
                            to_regclass('public.project_operation_receipt') IS NOT NULL,
                            EXISTS (SELECT 1 FROM pg_trigger WHERE tgname='paper_revision_snapshot_complete'
                                    AND NOT tgisinternal),
                            EXISTS (SELECT 1 FROM pg_constraint WHERE conname='project_revision_fingerprint_length_check'),
                            (SELECT count(*) >= 3 FROM pg_constraint
                             WHERE conrelid='public.paper_configuration'::regclass AND contype='f'),
                            (SELECT count(*) >= 5 FROM pg_constraint
                             WHERE conrelid='public.paper_configuration'::regclass AND contype='c')
                     """)) {
            assertTrue(result.next());
            for (int column = 1; column <= 8; column++) {
                assertTrue(result.getBoolean(column), "Paper persistence migration invariant missing at column " + column);
            }
        }
    }

    private static void verifyIdentitySchemaAndPrivileges(java.sql.Connection connection) throws Exception {
        try (var statement = connection.createStatement();
             var result = statement.executeQuery("""
                     SELECT to_regclass('public.auth_session_user_idx') IS NOT NULL,
                            to_regclass('public.pre_auth_session_expiry_idx') IS NOT NULL,
                            to_regclass('public.rate_limit_bucket_expiry_idx') IS NOT NULL,
                            to_regclass('public.password_reset_token_expiry_idx') IS NOT NULL,
                            to_regclass('public.email_verification_token_expiry_idx') IS NOT NULL,
                            to_regclass('public.auth_email_outbox_dispatch_idx') IS NOT NULL,
                            to_regclass('public.email_verification_token_id_user_unique') IS NOT NULL,
                            to_regclass('public.password_reset_token_id_user_unique') IS NOT NULL,
                            to_regclass('public.auth_email_outbox_verify_token_unique') IS NOT NULL,
                            to_regclass('public.auth_email_outbox_reset_token_unique') IS NOT NULL,
                            EXISTS (SELECT 1 FROM pg_trigger WHERE tgname='auth_email_outbox_token_expiry_guard' AND NOT tgisinternal),
                            has_table_privilege(current_user, 'public.auth_session', 'SELECT'),
                            has_table_privilege(current_user, 'public.auth_session', 'INSERT'),
                            has_table_privilege(current_user, 'public.auth_session', 'UPDATE'),
                            has_table_privilege(current_user, 'public.auth_session', 'DELETE'),
                            has_table_privilege(current_user, 'public.pre_auth_session', 'SELECT'),
                            has_table_privilege(current_user, 'public.pre_auth_session', 'INSERT'),
                            has_table_privilege(current_user, 'public.pre_auth_session', 'UPDATE'),
                            has_table_privilege(current_user, 'public.pre_auth_session', 'DELETE'),
                            has_table_privilege(current_user, 'public.rate_limit_bucket', 'SELECT'),
                            has_table_privilege(current_user, 'public.rate_limit_bucket', 'INSERT'),
                            has_table_privilege(current_user, 'public.rate_limit_bucket', 'UPDATE'),
                            has_table_privilege(current_user, 'public.rate_limit_bucket', 'DELETE'),
                            has_table_privilege(current_user, 'public.password_reset_token', 'SELECT'),
                            has_table_privilege(current_user, 'public.password_reset_token', 'INSERT'),
                            has_table_privilege(current_user, 'public.password_reset_token', 'UPDATE'),
                            has_table_privilege(current_user, 'public.password_reset_token', 'DELETE'),
                            has_table_privilege(current_user, 'public.email_verification_token', 'SELECT'),
                            has_table_privilege(current_user, 'public.email_verification_token', 'INSERT'),
                            has_table_privilege(current_user, 'public.email_verification_token', 'UPDATE'),
                            has_table_privilege(current_user, 'public.email_verification_token', 'DELETE'),
                            has_table_privilege(current_user, 'public.auth_email_outbox', 'INSERT'),
                            has_table_privilege(current_user, 'public.auth_email_outbox', 'SELECT'),
                            has_table_privilege(current_user, 'public.auth_email_outbox', 'UPDATE'),
                            has_table_privilege(current_user, 'public.auth_email_outbox', 'DELETE'),
                           has_table_privilege(current_user, 'public.flyway_schema_history', 'SELECT'),
                           has_table_privilege(current_user, 'public.project', 'SELECT'),
                           has_table_privilege(current_user, 'public.project', 'INSERT'),
                           has_table_privilege(current_user, 'public.app_user', 'SELECT'),
                           has_table_privilege(current_user, 'public.app_user', 'INSERT'),
                           to_regprocedure('public.cleanup_terminal_identity_records(integer)') IS NOT NULL,
                           has_function_privilege(current_user, 'public.cleanup_terminal_identity_records(integer)', 'EXECUTE')
                     """)) {
            result.next();
            for (int index = 1; index <= 11; index++) {
                assertTrue(result.getBoolean(index), "identity expiry/owner index must exist");
            }
            for (int index : new int[]{12,13,14})
                assertTrue(result.getBoolean(index), "runtime role must read, insert, and update sessions");
            assertFalse(result.getBoolean(15), "runtime role must not directly delete sessions");
            for (int index = 16; index <= 19; index++)
                assertTrue(result.getBoolean(index), "runtime role must manage pre-auth rows");
            for (int index = 20; index <= 23; index++)
                assertTrue(result.getBoolean(index), "runtime role must enforce and clean rate-limit buckets");
            for (int index : new int[]{24,25,26})
                assertTrue(result.getBoolean(index), "runtime role must read, insert, and update reset tokens");
            assertFalse(result.getBoolean(27), "runtime role must not directly delete reset tokens");
            for (int index : new int[]{28,29,30})
                assertTrue(result.getBoolean(index), "runtime role must read, insert, and update verification tokens");
            assertFalse(result.getBoolean(31), "runtime role must not directly delete verification tokens");
            assertTrue(result.getBoolean(32), "runtime role must insert outbox rows");
            for (int index=33; index<=35; index++)
                assertTrue(result.getBoolean(index), "runtime role must have required email outbox DML");
                assertFalse(result.getBoolean(36), "runtime role must not read migration history");
                assertTrue(result.getBoolean(37), "application role must read projects");
                assertTrue(result.getBoolean(38), "application role must create projects");
                assertTrue(result.getBoolean(39), "runtime role must read accounts");
                assertTrue(result.getBoolean(40), "runtime role must create pending accounts");
            assertTrue(result.getBoolean(41), "bounded identity-retention function must exist");
            assertTrue(result.getBoolean(42), "runtime role must invoke bounded identity cleanup");
        }
    }

    private static void verifyDeniedRuntimeOperations(java.sql.Connection connection) throws Exception {
        assertDenied(connection, "DELETE FROM project WHERE false");
        assertDenied(connection, "UPDATE project_operation_receipt SET operation_id=operation_id WHERE false");
        assertDenied(connection, "DELETE FROM project_operation_receipt WHERE false");
        assertDenied(connection, "DELETE FROM auth_session WHERE false");
        assertDenied(connection, "DELETE FROM password_reset_token WHERE false");
        assertDenied(connection, "DELETE FROM email_verification_token WHERE false");
    }

    private static void verifyRuntimeReceiptRead(java.sql.Connection connection) throws Exception {
        try (var statement = connection.createStatement();
             var result = statement.executeQuery("SELECT count(*) FROM project_operation_receipt WHERE false")) {
            assertTrue(result.next());
            assertEquals(0, result.getLong(1), "runtime role must execute receipt reads");
        }
    }

    private static void assertDenied(java.sql.Connection connection, String sql) throws Exception {
        var savepoint = connection.setSavepoint("acl_denied_operation");
        try (var statement = connection.createStatement()) {
            SQLException denied = assertThrows(SQLException.class, () -> statement.execute(sql),
                    "runtime role unexpectedly executed: " + sql);
            assertEquals("42501", denied.getSQLState(), "denial must be PostgreSQL insufficient_privilege");
        } finally {
            connection.rollback(savepoint);
            connection.releaseSavepoint(savepoint);
        }
    }

    private static void verifyProjectOwnershipConstraints(java.sql.Connection connection) throws Exception {
        try (var statement = connection.createStatement();
             var result = statement.executeQuery("""
                     SELECT to_regclass('public.project_owner_updated_idx') IS NOT NULL,
                            (SELECT count(*) FROM pg_constraint
                             WHERE conrelid = 'public.project_revision'::regclass AND contype = 'f')
                     """)) {
            result.next();
            assertTrue(result.getBoolean(1), "project owner/update index must exist");
            assertEquals(2, result.getInt(2), "revision ownership and studio foreign keys must exist");
        }

        Instant now = Instant.parse("2030-01-01T00:00:00Z");
        UUID ownerA = UUID.randomUUID();
        UUID ownerB = UUID.randomUUID();
        UUID projectId = UUID.randomUUID();
        insertActiveTestAccount(connection, ownerA, now);
        insertActiveTestAccount(connection, ownerB, now);
        try (var insertProject = connection.prepareStatement("""
                INSERT INTO project (id, owner_user_id, studio_type, name, created_at, updated_at,
                                     current_version, metadata_version)
                VALUES (?, ?, 'PAPER', 'ownership-test', ?, ?, 1, 1)
                """)) {
            insertProject.setObject(1, projectId);
            insertProject.setObject(2, ownerA);
            insertProject.setTimestamp(3, Timestamp.from(now));
            insertProject.setTimestamp(4, Timestamp.from(now));
            assertEquals(1, insertProject.executeUpdate());
        }

        try (var insertRevision = connection.prepareStatement("""
                INSERT INTO project_revision (id, project_id, owner_user_id, version, studio_type,
                    studio_schema_version, derivation_version, template_code, template_version, created_at,
                    configuration_hash)
                VALUES (?, ?, ?, 1, ?, 1, 'test', NULL, NULL, ?, ?)
                """)) {
            var wrongOwner = connection.setSavepoint();
            bindRevision(insertRevision, projectId, ownerB, "PAPER", now);
            assertForeignKeyViolation(insertRevision, "project_revision_project_id_owner_user_id_fkey",
                    "revision owner must match its project owner");
            connection.rollback(wrongOwner);
            assertTransactionUsable(connection);

            var wrongStudio = connection.setSavepoint();
            bindRevision(insertRevision, projectId, ownerA, "BOOK", now);
            assertForeignKeyViolation(insertRevision, "project_revision_project_id_studio_type_fkey",
                    "revision studio must match its project studio");
            connection.rollback(wrongStudio);
            assertTransactionUsable(connection);

            var invalidFingerprint = connection.setSavepoint();
            bindRevision(insertRevision, projectId, ownerA, "PAPER", now, new byte[]{1});
            assertConstraintViolation(insertRevision, "project_revision_fingerprint_length_check",
                    "revision fingerprints must contain exactly 32 bytes");
            connection.rollback(invalidFingerprint);
            assertTransactionUsable(connection);
        }
    }

    private static void insertActiveTestAccount(java.sql.Connection connection, UUID id, Instant now)
            throws Exception {
        try (var insert = connection.prepareStatement("""
                INSERT INTO app_user (id, email_normalized, registration_status, email_verified_at,
                    registration_expires_at, password_hash, credential_version, created_at, updated_at,
                    password_changed_at)
                VALUES (?, ?, 'ACTIVE', ?, NULL, 'synthetic-test-hash', 1, ?, ?, ?)
                """)) {
            insert.setObject(1, id);
            insert.setString(2, "ownership-" + UUID.randomUUID() + "@example.test");
            insert.setTimestamp(3, Timestamp.from(now));
            insert.setTimestamp(4, Timestamp.from(now));
            insert.setTimestamp(5, Timestamp.from(now));
            insert.setTimestamp(6, Timestamp.from(now));
            assertEquals(1, insert.executeUpdate());
        }
    }

    private static void bindRevision(java.sql.PreparedStatement insert, UUID projectId, UUID ownerId,
                                     String studioType, Instant now) throws Exception {
        bindRevision(insert, projectId, ownerId, studioType, now, new byte[32]);
    }

    private static void bindRevision(java.sql.PreparedStatement insert, UUID projectId, UUID ownerId,
                                     String studioType, Instant now, byte[] fingerprint) throws Exception {
        insert.setObject(1, UUID.randomUUID());
        insert.setObject(2, projectId);
        insert.setObject(3, ownerId);
        insert.setString(4, studioType);
        insert.setTimestamp(5, Timestamp.from(now));
        insert.setBytes(6, fingerprint);
    }

    private static void assertForeignKeyViolation(java.sql.PreparedStatement insert, String constraint,
                                                  String message) {
        SQLException exception = assertThrows(SQLException.class, insert::executeUpdate, message);
        assertEquals("23503", exception.getSQLState(), "expected a PostgreSQL foreign-key violation");
        var postgresException = assertInstanceOf(org.postgresql.util.PSQLException.class, exception);
        assertEquals(constraint, postgresException.getServerErrorMessage().getConstraint());
    }

    private static void verifyVerificationStateConstraints(java.sql.Connection connection) throws Exception {
        try (var insert = connection.prepareStatement("""
                INSERT INTO app_user (
                    id, email_normalized, registration_status, email_verified_at,
                    registration_expires_at, password_hash, credential_version,
                    created_at, updated_at, password_changed_at
                ) VALUES (?, ?, ?, ?, ?, ?, 1, ?, ?, ?)
                """)) {
            Instant now = Instant.parse("2030-01-01T00:00:00Z");
            insertAccount(insert, "PENDING_VERIFICATION", null, Timestamp.from(now.plusSeconds(3600)), now);
            assertEquals(1, insert.executeUpdate(), "valid pending account must be accepted");

            insertAccount(insert, "ACTIVE", Timestamp.from(now), null, now);
            assertEquals(1, insert.executeUpdate(), "valid active account must be accepted");

            var invalidPending = connection.setSavepoint();
            insertAccount(insert, "PENDING_VERIFICATION", Timestamp.from(now), Timestamp.from(now.plusSeconds(3600)), now);
            assertConstraintViolation(insert, "app_user_verification_status_consistency_check",
                    "pending account with a verification timestamp must be rejected");
            connection.rollback(invalidPending);
            assertTransactionUsable(connection);

            var invalidActiveUnverified = connection.setSavepoint();
            insertAccount(insert, "ACTIVE", null, null, now);
            assertConstraintViolation(insert, "app_user_verification_status_consistency_check",
                    "active account without a verification timestamp must be rejected");
            connection.rollback(invalidActiveUnverified);
            assertTransactionUsable(connection);

            var invalidActivePendingExpiry = connection.setSavepoint();
            insertAccount(insert, "ACTIVE", Timestamp.from(now), Timestamp.from(now.plusSeconds(3600)), now);
            SQLException exception = assertThrows(SQLException.class, insert::executeUpdate,
                    "active account with a pending expiry must be rejected by the legacy status/expiry check");
            assertEquals("23514", exception.getSQLState(), "expected a PostgreSQL check-constraint violation");
            var postgresException = assertInstanceOf(org.postgresql.util.PSQLException.class, exception);
            assertEquals("app_user_check", postgresException.getServerErrorMessage().getConstraint());
            connection.rollback(invalidActivePendingExpiry);
            assertTransactionUsable(connection);
        }
    }

    private static void assertConstraintViolation(java.sql.PreparedStatement insert, String constraint,
                                                  String message) {
        SQLException exception = assertThrows(SQLException.class, insert::executeUpdate, message);
        assertEquals("23514", exception.getSQLState(), "expected a PostgreSQL check-constraint violation");
        var postgresException = assertInstanceOf(org.postgresql.util.PSQLException.class, exception);
        assertEquals(constraint, postgresException.getServerErrorMessage().getConstraint());
    }

    private static void assertTransactionUsable(java.sql.Connection connection) throws Exception {
        try (var statement = connection.createStatement();
             var result = statement.executeQuery("SELECT 1")) {
            assertTrue(result.next());
            assertEquals(1, result.getInt(1));
        }
    }

    private static void insertAccount(java.sql.PreparedStatement insert, String status,
                                      Timestamp verifiedAt, Timestamp expiresAt, Instant now) throws Exception {
        insert.setObject(1, UUID.randomUUID());
        insert.setString(2, "test-" + UUID.randomUUID() + "@example.test");
        insert.setString(3, status);
        if (verifiedAt == null) insert.setNull(4, java.sql.Types.TIMESTAMP_WITH_TIMEZONE);
        else insert.setTimestamp(4, verifiedAt);
        if (expiresAt == null) insert.setNull(5, java.sql.Types.TIMESTAMP_WITH_TIMEZONE);
        else insert.setTimestamp(5, expiresAt);
        insert.setString(6, "synthetic-test-hash");
        insert.setTimestamp(7, Timestamp.from(now));
        insert.setTimestamp(8, Timestamp.from(now));
        insert.setTimestamp(9, Timestamp.from(now));
    }
}

package com.makerverse.platform.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.security.SecureRandom;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named = "MAKERVERSE_TEST_DATABASE_URL", matches = ".+")
class CursorNoncePostgresIntegrationTest {
    @Test
    void nonceAllocationIsUniqueAcrossConcurrentProviderInstances() throws Exception {
        var providerA = provider();
        var providerB = provider();
        byte[] first = providerA.nextNonce("test_cursor_key_v1");
        List<byte[]> allocated = java.util.Collections.synchronizedList(new ArrayList<>());
        int workers = 8;
        int perWorker = 16;
        try (var pool = Executors.newFixedThreadPool(workers)) {
            var futures = new ArrayList<java.util.concurrent.Future<?>>();
            for (int worker = 0; worker < workers; worker++) {
                int index = worker;
                futures.add(pool.submit(() -> {
                    var provider = index % 2 == 0 ? providerA : providerB;
                    for (int item = 0; item < perWorker; item++) allocated.add(provider.nextNonce("test_cursor_key_v1"));
                }));
            }
            for (var future : futures) future.get(20, TimeUnit.SECONDS);
        }
        Set<String> distinct = new HashSet<>();
        distinct.add(java.util.HexFormat.of().formatHex(first));
        allocated.forEach(nonce -> distinct.add(java.util.HexFormat.of().formatHex(nonce)));
        assertEquals(1 + workers * perWorker, distinct.size(), "database allocation must prevent collisions across provider instances");
        for (byte[] nonce : allocated) assertArrayEquals(java.util.Arrays.copyOf(first, 4), java.util.Arrays.copyOf(nonce, 4),
                "the prefix for one key ID remains stable across provider instances");
    }

    @Test
    void allocationIsNotReusedAfterCallerRollbackAndRuntimePrivilegesAreNarrow() throws Exception {
        String url = System.getenv("MAKERVERSE_TEST_DATABASE_URL");
        String user = System.getenv("MAKERVERSE_TEST_DATABASE_USER");
        String password = System.getenv("MAKERVERSE_TEST_DATABASE_PASSWORD");
        byte[] rolledBack;
        try (var connection = DriverManager.getConnection(url, user, password)) {
            connection.setAutoCommit(false);
            try (var statement = connection.prepareStatement("SELECT public.allocate_cursor_nonce(?, ?)");) {
                statement.setString(1, "rollback_cursor_key_v1");
                statement.setBytes(2, new byte[]{1, 2, 3, 4});
                try (var result = statement.executeQuery()) { assertTrue(result.next()); rolledBack = result.getBytes(1); }
            }
            connection.rollback();
        }
        byte[] afterRollback = provider().nextNonce("rollback_cursor_key_v1");
        assertNotEquals(java.util.HexFormat.of().formatHex(rolledBack), java.util.HexFormat.of().formatHex(afterRollback));
        assertTrue(java.nio.ByteBuffer.wrap(afterRollback, 4, 8).getLong()
                > java.nio.ByteBuffer.wrap(rolledBack, 4, 8).getLong(), "PostgreSQL sequence values are not rolled back or reused");

        try (var connection = DriverManager.getConnection(url, user, password);
             var statement = connection.createStatement();
             var result = statement.executeQuery("""
                     SELECT has_function_privilege(current_user, 'public.allocate_cursor_nonce(text,bytea)', 'EXECUTE'),
                            has_table_privilege(current_user, 'public.cursor_nonce_key_prefix', 'SELECT'),
                            has_table_privilege(current_user, 'public.cursor_nonce_key_prefix', 'INSERT'),
                            has_sequence_privilege(current_user, 'public.cursor_nonce_counter_seq', 'USAGE'),
                            EXISTS (SELECT 1 FROM pg_proc p JOIN pg_namespace n ON n.oid=p.pronamespace,
                                      LATERAL aclexplode(COALESCE(p.proacl, acldefault('f', p.proowner))) a
                                    WHERE n.nspname='public' AND p.proname='allocate_cursor_nonce'
                                      AND a.grantee=0 AND a.privilege_type='EXECUTE')
                     """)) {
            assertTrue(result.next());
            assertTrue(result.getBoolean(1), "the application may allocate only through the guarded function");
            assertFalse(result.getBoolean(2));
            assertFalse(result.getBoolean(3));
            assertFalse(result.getBoolean(4));
            assertFalse(result.getBoolean(5), "PUBLIC must not execute the allocator");
        }
    }

    private static PostgresCursorNonceProvider provider() {
        var dataSource = new DriverManagerDataSource(System.getenv("MAKERVERSE_TEST_DATABASE_URL"),
                System.getenv("MAKERVERSE_TEST_DATABASE_USER"), System.getenv("MAKERVERSE_TEST_DATABASE_PASSWORD"));
        return new PostgresCursorNonceProvider(new JdbcTemplate(dataSource), new SecureRandom());
    }
}

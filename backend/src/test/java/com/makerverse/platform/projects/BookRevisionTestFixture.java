package com.makerverse.platform.projects;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

/** Valid Book snapshot for tests concerned only with project metadata and retention. */
final class BookRevisionTestFixture {
    static final byte[] SNAPSHOT = """
            {"catalogueVersion":null,"configuration":{"bindingType":"SADDLE_STITCH","margins":{"bottomMm":"0","leftMm":"0","rightMm":"0","topMm":"0"},"printedPageCount":8,"sheetHeightMm":"140","sheetWidthMm":"200","signatureCapacity":8,"stockThicknessMm":"0.1","trimHeightMm":"140","trimWidthMm":"100"},"derivationVersion":"BOOK-DIGITAL-1","profileSnapshots":[],"studio":"BOOK","studioSchemaVersion":1,"template":null}"""
            .getBytes(StandardCharsets.UTF_8);
    static final byte[] HASH;
    static {
        try { HASH = MessageDigest.getInstance("SHA-256").digest(SNAPSHOT); }
        catch (java.security.NoSuchAlgorithmException impossible) { throw new ExceptionInInitializerError(impossible); }
    }
    static void subtype(Connection connection, UUID revision) throws SQLException {
        try (var insert = connection.prepareStatement(
                "INSERT INTO book_configuration(revision_id,studio_type,canonical_configuration) VALUES (?,'BOOK',?)")) {
            insert.setObject(1, revision); insert.setBytes(2, SNAPSHOT); insert.executeUpdate();
        }
    }
    private BookRevisionTestFixture() { }
}

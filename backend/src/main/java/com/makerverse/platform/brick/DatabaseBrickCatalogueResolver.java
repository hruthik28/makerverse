package com.makerverse.platform.brick;

import com.makerverse.brick.BrickCatalogueRelease;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.security.MessageDigest;
import java.util.Map;

/** Resolves only exact immutable bundled releases whose database manifest agrees with the code. */
@Component
public final class DatabaseBrickCatalogueResolver implements BrickCatalogueResolver {
    private final JdbcTemplate jdbc;
    private final Map<String, BrickCatalogueRelease> bundled = Map.of(
            BrickCatalogueRelease.T10_CANDIDATE_1, BrickCatalogueRelease.t10Candidate());

    public DatabaseBrickCatalogueResolver(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override public BrickCatalogueRelease resolve(String releaseId, int version) {
        byte[] storedDigest;
        try {
            storedDigest = jdbc.queryForObject("""
                    SELECT content_sha256 FROM brick_catalogue_release
                     WHERE catalogue_version=? AND release_id=?
                    """, byte[].class, version, releaseId);
        } catch (org.springframework.dao.EmptyResultDataAccessException missing) {
            throw new BrickCatalogueReleaseException();
        }
        BrickCatalogueRelease release = bundled.get(releaseId);
        if (release == null || release.version() != version
                || !MessageDigest.isEqual(storedDigest, release.contentSha256())) {
            throw new BrickCatalogueReleaseException();
        }
        return release;
    }
}

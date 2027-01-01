package com.makerverse.platform.brick;

import com.makerverse.brick.BrickDesign;
import com.makerverse.platform.projects.BookMutationCoordinator;
import java.util.UUID;
import java.util.Objects;
import tools.jackson.databind.ObjectMapper;

/** Internal mutation boundary. No hosted controller or bean is registered by this class. */
public final class FencedBrickMutations {
    private final BookMutationCoordinator coordinator;
    private final BrickProjectPersistence persistence;
    private final ObjectMapper mapper;

    public FencedBrickMutations(BookMutationCoordinator coordinator, BrickProjectPersistence persistence, ObjectMapper mapper) {
        this.coordinator = Objects.requireNonNull(coordinator);
        this.persistence = Objects.requireNonNull(persistence);
        this.mapper = Objects.requireNonNull(mapper);
    }

    public BookMutationCoordinator.Result execute(UUID owner, UUID project, UUID operation, String deadline,
            Long expectedVersion, BrickDesign design, int catalogueVersion) {
        Objects.requireNonNull(owner);
        if ((project == null) != (expectedVersion == null)) throw new IllegalArgumentException("Invalid revision identity");
        if (project != null) persistence.requireOwned(owner, project);
        byte[] identity = persistence.requestIdentity(design, catalogueVersion, expectedVersion);
        return coordinator.execute(owner, project, operation, deadline, identity, (connection, boundary) -> {
            var saved = persistence.writeFenced(connection, owner, project, expectedVersion, design, catalogueVersion, mapper);
            return new BookMutationCoordinator.Result(saved.projectId(), saved.revisionId(), saved.version());
        });
    }
}

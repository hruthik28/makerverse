package com.makerverse.platform.brick;

import com.makerverse.brick.BrickCatalogueRelease;

public interface BrickCatalogueResolver {
    BrickCatalogueRelease resolve(String releaseId, int version);
}

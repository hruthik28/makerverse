package com.makerverse.brick;

/** Half-open integer-grid occupied bounds. */
public record BrickBounds(long minX, long minY, long minZ, long maxX, long maxY, long maxZ) { }

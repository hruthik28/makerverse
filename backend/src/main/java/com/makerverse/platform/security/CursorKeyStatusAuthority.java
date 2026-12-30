package com.makerverse.platform.security;

/** Deployment-managed, current key status. Implementations must fail when authority is unavailable. */
@FunctionalInterface
public interface CursorKeyStatusAuthority {
    enum Status { ACTIVE, DECRYPT_ONLY, REVOKED }
    Status status(String keyId);
}

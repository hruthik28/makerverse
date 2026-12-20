package com.makerverse.identity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class Argon2PasswordHasherTest {
    private final Argon2PasswordHasher hasher = new Argon2PasswordHasher();

    @Test
    void storesSelfDescribingArgon2idHashAndVerifiesWithoutChangingPassword() {
        String password = "correct horse battery staple";
        String encoded = hasher.encode(password);

        assertTrue(encoded.startsWith("$argon2id$v=19$m=19456,t=2,p=1$"));
        assertTrue(hasher.matches(password, encoded));
        assertFalse(hasher.matches(password + " ", encoded));
        assertFalse(encoded.contains(password));
    }
}

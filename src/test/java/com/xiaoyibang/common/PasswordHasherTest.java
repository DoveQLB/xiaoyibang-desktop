package com.xiaoyibang.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordHasherTest {
    @Test
    void saltedPbkdf2RoundTripAndRejectsWrongPassword() {
        String first = PasswordHasher.hash("User@123");
        String second = PasswordHasher.hash("User@123");
        assertNotEquals(first, second);
        assertFalse(first.contains("User@123"));
        assertTrue(PasswordHasher.verify("User@123", first));
        assertFalse(PasswordHasher.verify("wrong-password", first));
        assertFalse(PasswordHasher.verify("User@123", "broken-hash"));
    }
}

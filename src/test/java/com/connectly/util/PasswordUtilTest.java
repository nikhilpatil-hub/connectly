package com.connectly.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordUtilTest {

    @Test
    void hashesAndVerifiesCorrectPassword() {
        String hash = PasswordUtil.hash("StrongPass@123");
        assertNotNull(hash);
        assertNotEquals("StrongPass@123", hash);
        assertTrue(hash.startsWith("$2a$") || hash.startsWith("$2b$"));
        assertTrue(PasswordUtil.verify("StrongPass@123", hash));
    }

    @Test
    void rejectsWrongAndBlankPasswords() {
        String hash = PasswordUtil.hash("demo1234");
        assertFalse(PasswordUtil.verify("wrong", hash));
        assertFalse(PasswordUtil.verify("", hash));
        assertFalse(PasswordUtil.verify(null, hash));
        assertFalse(PasswordUtil.verify("demo1234", null));
        assertFalse(PasswordUtil.verify("demo1234", "not-a-bcrypt-hash"));
    }
}

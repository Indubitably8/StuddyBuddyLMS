package com.studdybuddy;

import com.studdybuddy.server.security.Passwords;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordsTest {
    @Test
    void sameInputHashesDifferentlyAndVerifies() {
        final String first = Passwords.hash("hunter2");
        final String second = Passwords.hash("hunter2");
        assertTrue(first.startsWith("$argon2id$v=19$m=19456,t=2,p=1$"));
        assertNotEquals(first, second);
        assertTrue(Passwords.verify("hunter2", first));
        assertTrue(Passwords.verify("hunter2", second));
    }

    @Test
    void rejectsWrongPasswordAndMalformedHashes() {
        final String stored = Passwords.hash("hunter2");
        assertFalse(Passwords.verify("hunter3", stored));
        assertFalse(Passwords.verify("hunter2", "hunter2"));
        assertFalse(Passwords.verify("hunter2", "$argon2id$v=19$m=x,t=2,p=1$AAAA$AAAA"));
        assertFalse(Passwords.verify("hunter2", null));
    }
}

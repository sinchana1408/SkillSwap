package com.skillswap;

import com.skillswap.security.StrongPasswordValidator;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StrongPasswordValidatorTest {
    @Test void enforcesStrengthAndBcryptByteLimit() {
        assertTrue(StrongPasswordValidator.valid(UUID.randomUUID() + "A!1"));
        assertFalse(StrongPasswordValidator.valid(null));
        assertFalse(StrongPasswordValidator.valid("short"));
        assertFalse(StrongPasswordValidator.valid("é".repeat(36) + "A1!"));
    }
}

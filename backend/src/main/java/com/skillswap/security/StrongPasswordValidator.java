package com.skillswap.security;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.nio.charset.StandardCharsets;

public class StrongPasswordValidator implements ConstraintValidator<StrongPassword, String> {
    @Override public boolean isValid(String value, ConstraintValidatorContext context) {
        return valid(value);
    }
    public static boolean valid(String value) {
        if (value == null || value.length() < 12 || value.length() > 72 || value.getBytes(StandardCharsets.UTF_8).length > 72) return false;
        return value.codePoints().anyMatch(Character::isLetter) && value.codePoints().anyMatch(Character::isDigit)
            && value.codePoints().anyMatch(c -> !Character.isLetterOrDigit(c) && !Character.isWhitespace(c));
    }
}


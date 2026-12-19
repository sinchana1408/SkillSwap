package com.skillswap.security;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.*;

@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = StrongPasswordValidator.class)
public @interface StrongPassword {
    String message() default "Use 12 to 72 UTF-8 bytes with a letter, digit and symbol";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}


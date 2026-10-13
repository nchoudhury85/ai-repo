package com.example.authservice.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.*;

/**
 * Caps a string's size in UTF-8 BYTES. BCrypt only uses the first 72 bytes of its input, so a
 * 128-character password of multi-byte characters would otherwise be silently truncated (or
 * rejected by the encoder with a 500). {@code @Size} counts chars, which is not the same thing.
 */
@Documented
@Constraint(validatedBy = MaxUtf8BytesValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface MaxUtf8Bytes {
    int value();
    String message() default "Must be at most {value} bytes when UTF-8 encoded";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}

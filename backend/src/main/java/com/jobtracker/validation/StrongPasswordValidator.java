package com.jobtracker.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.nio.charset.StandardCharsets;

/**
 * Enforces a balanced password policy compatible with BCrypt's 72-byte limit:
 * at least 10 characters, at most 72 UTF-8 bytes, and at least one letter plus
 * at least one digit or special character.
 */
public class StrongPasswordValidator implements ConstraintValidator<StrongPassword, String> {

    public static final int MIN_LENGTH = 10;
    public static final int MAX_UTF8_BYTES = 72;

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isBlank()) {
            return true;
        }

        if (value.length() < MIN_LENGTH) {
            return fail(context, "Password must be at least " + MIN_LENGTH + " characters long");
        }

        if (value.getBytes(StandardCharsets.UTF_8).length > MAX_UTF8_BYTES) {
            return fail(context, "Password must not exceed " + MAX_UTF8_BYTES + " bytes");
        }

        boolean hasLetter = false;
        boolean hasDigitOrSpecial = false;
        for (int i = 0; i < value.length(); ) {
            int cp = value.codePointAt(i);
            if (Character.isLetter(cp)) {
                hasLetter = true;
            } else if (Character.isDigit(cp) || !Character.isWhitespace(cp)) {
                hasDigitOrSpecial = true;
            }
            if (hasLetter && hasDigitOrSpecial) {
                return true;
            }
            i += Character.charCount(cp);
        }

        return fail(context, "Password must include at least one letter and one number or special character");
    }

    private boolean fail(ConstraintValidatorContext context, String message) {
        if (context != null) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(message).addConstraintViolation();
        }
        return false;
    }
}

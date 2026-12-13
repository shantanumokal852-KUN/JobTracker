package com.jobtracker.validation;

import com.jobtracker.dto.auth.RegisterRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class StrongPasswordValidatorUnitTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    private final StrongPasswordValidator passwordValidator = new StrongPasswordValidator();
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @BeforeAll
    static void initValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        if (validatorFactory != null) {
            validatorFactory.close();
        }
    }

    @Test
    void shouldAcceptBalancedPasswordsUpTo72Utf8BytesCompatibleWithBCrypt() {
        String seventyTwoBytes = "a1" + "b".repeat(70);

        assertThat(passwordValidator.isValid("jobtracker2026", null)).isTrue();
        assertThat(passwordValidator.isValid("my-passphrase", null)).isTrue();
        assertThat(passwordValidator.isValid("TrackJobs1", null)).isTrue();
        assertThat(passwordValidator.isValid("StrongPass123!", null)).isTrue();
        assertThat(passwordValidator.isValid(seventyTwoBytes, null)).isTrue();

        String hash = passwordEncoder.encode(seventyTwoBytes);
        assertThat(passwordEncoder.matches(seventyTwoBytes, hash)).isTrue();
    }

    @Test
    void shouldRejectTooShortExcessivelyLongAndWeakPasswordsWithClearMessages() {
        assertThat(passwordMessages("Pass123!")).containsExactly("Password must be at least 10 characters long");
        assertThat(passwordMessages("Abcdef12!")).containsExactly("Password must be at least 10 characters long");

        String seventyThreeAsciiBytes = "a1" + "b".repeat(71);
        assertThat(passwordMessages(seventyThreeAsciiBytes)).containsExactly("Password must not exceed 72 bytes");

        String multiByteOver72Bytes = "a1" + "\uD83D\uDE00".repeat(20);
        assertThat(passwordMessages(multiByteOver72Bytes)).containsExactly("Password must not exceed 72 bytes");

        assertThat(passwordMessages("abcdefghij"))
                .containsExactly("Password must include at least one letter and one number or special character");
        assertThat(passwordMessages("1234567890"))
                .containsExactly("Password must include at least one letter and one number or special character");
        assertThat(passwordMessages("!!!!!!!!!!"))
                .containsExactly("Password must include at least one letter and one number or special character");
        assertThat(passwordMessages("   ")).containsExactly("Password is required");
    }

    private Set<String> passwordMessages(String password) {
        RegisterRequest request = new RegisterRequest("Jane Doe", "jane@example.com", password);
        return validator.validate(request).stream()
                .filter(v -> "password".equals(v.getPropertyPath().toString()))
                .map(ConstraintViolation::getMessage)
                .collect(java.util.stream.Collectors.toSet());
    }
}

package com.jobtracker.exception;

import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerUnitTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void shouldReturn409ConflictForUniqueConstraintViolationsWithoutExposingDatabaseInternals() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/register");
        SQLException sqlEx = new SQLException(
                "Duplicate entry 'alice@example.com' for key 'users.uk_users_email'",
                "23000",
                1062
        );
        ConstraintViolationException hibernateEx = new ConstraintViolationException(
                "could not execute statement",
                sqlEx,
                "insert into users ...",
                ConstraintViolationException.ConstraintKind.UNIQUE,
                "uk_users_email"
        );
        DataIntegrityViolationException springEx = new DataIntegrityViolationException("duplicate key", hibernateEx);

        ResponseEntity<ApiErrorResponse> response = handler.handleDataIntegrityViolation(springEx, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().status()).isEqualTo(409);
        assertThat(response.getBody().message()).isEqualTo("An account with this email already exists");
        assertThat(response.getBody().message()).doesNotContain("Duplicate entry", "insert into", "uk_users_email");
        assertThat(response.getBody().path()).isEqualTo("/api/v1/auth/register");
    }

    @Test
    void shouldReturn409ForGoalUniqueConstraintAnd400ForNonUniqueIntegrityViolations() {
        MockHttpServletRequest goalRequest = new MockHttpServletRequest("POST", "/api/v1/goals");
        ConstraintViolationException goalUnique = new ConstraintViolationException(
                "duplicate",
                new SQLException("Duplicate entry", "23505", 23505),
                "insert into goals ...",
                ConstraintViolationException.ConstraintKind.UNIQUE,
                "uk_goals_user_period_start"
        );
        ResponseEntity<ApiErrorResponse> goalResponse = handler.handleDataIntegrityViolation(
                new DataIntegrityViolationException("duplicate", goalUnique),
                goalRequest
        );
        assertThat(goalResponse.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(goalResponse.getBody()).isNotNull();
        assertThat(goalResponse.getBody().message())
                .isEqualTo("A goal for this period type and start date already exists");

        ConstraintViolationException fkViolation = new ConstraintViolationException(
                "fk error",
                new SQLException("Cannot add or update a child row", "23000", 1452),
                "insert into follow_ups ...",
                ConstraintViolationException.ConstraintKind.OTHER,
                "fk_follow_ups_application"
        );
        ResponseEntity<ApiErrorResponse> nonUniqueResponse = handler.handleDataIntegrityViolation(
                new DataIntegrityViolationException("fk violation", fkViolation),
                new MockHttpServletRequest("POST", "/api/v1/follow-ups")
        );
        assertThat(nonUniqueResponse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(nonUniqueResponse.getBody()).isNotNull();
        assertThat(nonUniqueResponse.getBody().message()).isEqualTo("Request violates data integrity constraints");
    }
}

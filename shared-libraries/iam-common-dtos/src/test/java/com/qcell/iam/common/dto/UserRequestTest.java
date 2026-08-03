/**
 * qcell
 * unit tests for user request dto validation
 */
package com.qcell.iam.common.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * tests validation rules for user request dto.
 * 
 * @since 1.0.0
 */
class UserRequestTest {

    private static Validator validator;

    @BeforeAll
    static void setUp() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @Test
    void testValidUserRequest() {
        // given
        UserRequest request = createValidUserRequest();

        // when
        Set<ConstraintViolation<UserRequest>> violations = validator.validate(request);

        // then
        assertTrue(violations.isEmpty(), "valid user request should have no violations");
    }

    @Test
    void testEmailRequired() {
        // given
        UserRequest request = createValidUserRequest();
        request.setEmail(null);

        // when
        Set<ConstraintViolation<UserRequest>> violations = validator.validate(request);

        // then
        assertEquals(1, violations.size());
        assertTrue(violations.stream()
                .anyMatch(v -> v.getMessage().equals("email is required")));
    }

    @Test
    void testEmailInvalid() {
        // given
        UserRequest request = createValidUserRequest();
        request.setEmail("invalid-email");

        // when
        Set<ConstraintViolation<UserRequest>> violations = validator.validate(request);

        // then
        assertEquals(1, violations.size());
        assertTrue(violations.stream()
                .anyMatch(v -> v.getMessage().equals("email must be valid")));
    }

    @Test
    void testDisplayNameRequired() {
        // given
        UserRequest request = createValidUserRequest();
        request.setDisplayName(null);

        // when
        Set<ConstraintViolation<UserRequest>> violations = validator.validate(request);

        // then
        assertEquals(1, violations.size());
        assertTrue(violations.stream()
                .anyMatch(v -> v.getMessage().equals("display name is required")));
    }

    @Test
    void testDisplayNameTooLong() {
        // given
        UserRequest request = createValidUserRequest();
        request.setDisplayName("a".repeat(257)); // exceeds 256 character limit

        // when
        Set<ConstraintViolation<UserRequest>> violations = validator.validate(request);

        // then
        assertEquals(1, violations.size());
        assertTrue(violations.stream()
                .anyMatch(v -> v.getMessage().contains("display name must be between 1 and 256 characters")));
    }

    @Test
    void testBuilderDefaults() {
        // given/when
        UserRequest request = UserRequest.builder()
                .email("test@qcell.com")
                .displayName("Test User")
                .build();

        // then
        assertTrue(request.getAccountEnabled());
    }

    @Test
    void testAccountEnabledCanBeSetToFalse() {
        // given/when
        UserRequest request = UserRequest.builder()
                .email("test@qcell.com")
                .displayName("Test User")
                .accountEnabled(false)
                .build();

        // then
        assertFalse(request.getAccountEnabled());
    }

    private UserRequest createValidUserRequest() {
        return UserRequest.builder()
                .email("test.user@qcell.com")
                .displayName("Test User")
                .accountEnabled(true)
                .build();
    }
}


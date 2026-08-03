# iam-common-dtos

shared data transfer objects for qcell iam platform

## overview

this library provides common dtos used across all iam microservices including token service, user management service, group management service, and role management service.

## features

- ✅ standard request/response objects
- ✅ jakarta validation annotations
- ✅ jackson json serialization support
- ✅ lombok for boilerplate reduction
- ✅ comprehensive javadoc documentation
- ✅ >80% unit test coverage

## dtos included

### user management
- `UserRequest` - user creation/update request with validation
- `UserResponse` - user details response from azure ad

### token management
- `TokenRequest` - jwt token generation request
- `TokenResponse` - jwt token response with metadata

### error handling
- `ErrorResponse` - standard error response format
- `ValidationError` - field-level validation error

## usage

### maven dependency

```xml
<dependency>
    <groupId>com.qcell.iam</groupId>
    <artifactId>iam-common-dtos</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

### example: user creation request

```java
UserRequest request = UserRequest.builder()
    .email("john.doe@qcell.com")
    .displayName("John Doe")
    .accountEnabled(true)
    .build();

// validation happens automatically with @Valid annotation
Set<ConstraintViolation<UserRequest>> violations = validator.validate(request);
```

### example: error response

```java
// validation error
ErrorResponse error = ErrorResponse.validationError(
    400,
    "validation failed",
    "/api/users",
    "corr-123",
    List.of(
        ValidationError.builder()
            .field("email")
            .rejectedValue("invalid")
            .message("email must be valid")
            .build()
    )
);

// general error
ErrorResponse error = ErrorResponse.of(
    401,
    "INVALID_CREDENTIALS",
    "authentication failed",
    "client credentials are invalid",
    "/api/auth/token",
    "corr-456"
);
```

## validation rules

### user request
- **email**: required, valid email format
- **displayName**: required, 1-256 characters
- **accountEnabled**: optional, defaults to true

note: detailed user fields (givenName, surname, jobTitle, etc.) are managed by azure ad and not stored in fabric database.

### token request
- **clientId**: required
- **clientSecret**: required
- **scope**: required

## building

```bash
mvn clean install
```

## testing

```bash
mvn test
```

## test coverage

- 15 unit tests
- 100% pass rate
- covers all validation scenarios

## version

1.0.0-SNAPSHOT


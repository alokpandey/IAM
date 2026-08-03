# iam-security-starter

spring boot security starter for qcell iam platform with jwt validation and oauth2 support

## overview

this library provides production-ready security configuration for iam microservices including jwt token validation, role-based authorization, correlation id tracking, and comprehensive error handling.

## features

- ✅ jwt token validation with oauth2 resource server
- ✅ role-based authorization with `@RequireRole` annotation
- ✅ correlation id filter for distributed tracing
- ✅ security exception handling with standard error responses
- ✅ spring boot auto-configuration
- ✅ >80% unit test coverage

## components

### jwt security configuration
- validates jwt tokens from azure ad
- configures oauth2 resource server
- validates issuer, audience, and expiration
- stateless session management

### role authorization aspect
- `@RequireRole` annotation for method-level authorization
- supports OR logic (any role) and AND logic (all roles)
- extracts roles from jwt claims and spring security authorities
- integrates with azure ad roles and scopes

### correlation id filter
- generates or extracts correlation id from request header
- adds correlation id to mdc for logging
- includes correlation id in response header
- supports distributed tracing

### security exception handler
- handles access denied (403)
- handles authentication failures (401)
- handles invalid bearer tokens (401)
- returns standard error responses with correlation id

## usage

### maven dependency

```xml
<dependency>
    <groupId>com.qcell.iam</groupId>
    <artifactId>iam-security-starter</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

### configuration

add to `application.yml`:

```yaml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: https://login.microsoftonline.com/{tenant-id}/v2.0
          audiences:
            - api://{client-id}
```

### example: role-based authorization

```java
@RestController
@RequestMapping("/api/users")
public class UserController {

    // requires user.write OR user.admin role
    @RequireRole({"user.write", "user.admin"})
    @PostMapping
    public UserResponse createUser(@Valid @RequestBody UserRequest request) {
        // only users with user.write or user.admin role can execute this
        return userService.createUser(request);
    }

    // requires BOTH user.admin AND user.delete roles
    @RequireRole(value = {"user.admin", "user.delete"}, requireAll = true)
    @DeleteMapping("/{userId}")
    public void deleteUser(@PathVariable String userId) {
        // only users with both roles can execute this
        userService.deleteUser(userId);
    }

    // public endpoint (no authentication required)
    @GetMapping("/health")
    public String health() {
        return "OK";
    }
}
```

### example: correlation id in logs

```java
import com.qcell.iam.security.filter.CorrelationIdFilter;

@Service
public class UserService {
    
    public void createUser(UserRequest request) {
        String correlationId = CorrelationIdFilter.getCorrelationId();
        log.info("creating user with correlation id: {}", correlationId);
        // correlation id is automatically added to mdc
    }
}
```

### example: custom error handling

the library automatically handles security exceptions and returns standard error responses:

```json
{
  "status": 403,
  "errorCode": "ACCESS_DENIED",
  "message": "access denied",
  "details": "insufficient permissions. required roles: [user.admin]",
  "path": "/api/users",
  "timestamp": "2024-01-15T10:30:00Z",
  "correlationId": "abc-123-def-456"
}
```

## auto-configuration

the library uses spring boot auto-configuration. the following beans are automatically configured:

- `JwtSecurityConfig` - jwt security configuration
- `SecurityExceptionHandler` - global exception handler
- `RoleAuthorizationAspect` - role authorization aspect
- `CorrelationIdFilter` - correlation id filter

## public endpoints

the following endpoints are public by default (no authentication required):

- `/actuator/health`
- `/actuator/info`
- `/api/*/health`

to customize, override the `SecurityFilterChain` bean in your application.

## jwt token structure

the library expects jwt tokens with the following structure:

```json
{
  "iss": "https://login.microsoftonline.com/{tenant-id}/v2.0",
  "aud": "api://{client-id}",
  "sub": "user-id",
  "roles": ["user.write", "user.admin"],
  "scp": "user.read user.delete",
  "exp": 1234567890
}
```

roles can be in:
- `roles` claim (array of strings)
- `scp` claim (space-separated string)
- spring security authorities (with ROLE_ or SCOPE_ prefix)

## testing

```bash
mvn test
```

## test coverage

- 11 unit tests
- 100% pass rate
- covers jwt validation, role authorization, correlation id, and error handling

## version

1.0.0-SNAPSHOT


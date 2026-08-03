/**
 * qcell
 * unit tests for user graph service
 */
package com.qcell.iam.graph.service;

import com.microsoft.graph.models.User;
import com.microsoft.graph.directory.DirectoryRequestBuilder;
import com.microsoft.graph.directory.deleteditems.DeletedItemsRequestBuilder;
import com.microsoft.graph.directory.deleteditems.item.DirectoryObjectItemRequestBuilder;
import com.microsoft.graph.serviceclient.GraphServiceClient;
import com.microsoft.kiota.ApiException;
import com.microsoft.graph.users.UsersRequestBuilder;
import com.microsoft.graph.users.item.UserItemRequestBuilder;
import com.qcell.iam.common.dto.UserRequest;
import com.qcell.iam.common.dto.UserResponse;
import com.qcell.iam.graph.exception.GraphApiException;
import com.qcell.iam.graph.exception.UserAlreadyExistsException;
import com.qcell.iam.graph.exception.UserNotFoundException;
import com.qcell.iam.graph.mapper.ExtensionAttributeMapper;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * tests user graph service functionality.
 * 
 * @since 1.0.0
 */
@ExtendWith(MockitoExtension.class)
class UserGraphServiceTest {

    private UserGraphService service;

    @Mock
    private GraphServiceClient graphClient;

    @Mock
    private ExtensionAttributeMapper extensionMapper;

    @Mock
    private UsersRequestBuilder usersRequestBuilder;

    @Mock
    private UserItemRequestBuilder userItemRequestBuilder;

    @Mock
    private DirectoryRequestBuilder directoryRequestBuilder;

    @Mock
    private DeletedItemsRequestBuilder deletedItemsRequestBuilder;

    @Mock
    private DirectoryObjectItemRequestBuilder directoryObjectItemRequestBuilder;

    private Retry retry;
    private CircuitBreaker circuitBreaker;

    @BeforeEach
    void setUp() {
        // create real retry and circuit breaker with permissive config for testing
        RetryConfig retryConfig = RetryConfig.custom()
                .maxAttempts(1)
                .build();
        retry = Retry.of("test", retryConfig);

        CircuitBreakerConfig circuitBreakerConfig = CircuitBreakerConfig.custom()
                .slidingWindowSize(10)
                .build();
        circuitBreaker = CircuitBreaker.of("test", circuitBreakerConfig);

        service = new UserGraphService(graphClient, extensionMapper, retry, circuitBreaker);
    }

    @Test
    void testCreateUserSuccess() {
        // given
        UserRequest request = UserRequest.builder()
                .email("test@qcell.com")
                .displayName("Test User")
                .accountEnabled(true)
                .build();

        User createdUser = new User();
        createdUser.setId("user-123");
        createdUser.setUserPrincipalName("test@qcell.com");
        createdUser.setMail("test@qcell.com");
        createdUser.setDisplayName("Test User");
        createdUser.setGivenName("Test");
        createdUser.setSurname("User");
        createdUser.setAccountEnabled(true);
        createdUser.setCreatedDateTime(OffsetDateTime.now());

        when(extensionMapper.toExtensionAttributes(request)).thenReturn(new HashMap<>());
        when(graphClient.users()).thenReturn(usersRequestBuilder);
        when(usersRequestBuilder.post(any(User.class))).thenReturn(createdUser);

        // when
        UserResponse response = service.createUser(request);

        // then
        assertNotNull(response);
        assertEquals("user-123", response.getId());
        assertEquals("test@qcell.com", response.getEmail());
        assertEquals("Test User", response.getDisplayName());
        assertTrue(response.getAccountEnabled());

        verify(graphClient.users()).post(any(User.class));
    }

    @Test
    void testCreateUserWithExtensionAttributes() {
        // given
        Map<String, String> extensionAttrs = new HashMap<>();
        extensionAttrs.put("employeeId", "EMP001");
        extensionAttrs.put("department", "Engineering");

        UserRequest request = UserRequest.builder()
                .email("test@qcell.com")
                .displayName("Test User")
                .accountEnabled(true)
                .build();

        Map<String, Object> extensions = new HashMap<>();
        extensions.put("extension_employeeId", "EMP001");
        extensions.put("extension_department", "Engineering");

        User createdUser = new User();
        createdUser.setId("user-123");
        createdUser.setUserPrincipalName("test@qcell.com");
        createdUser.setMail("test@qcell.com");
        createdUser.setDisplayName("Test User");

        when(extensionMapper.toExtensionAttributes(request)).thenReturn(extensions);
        when(graphClient.users()).thenReturn(usersRequestBuilder);
        when(usersRequestBuilder.post(any(User.class))).thenReturn(createdUser);

        // when
        UserResponse response = service.createUser(request);

        // then
        assertNotNull(response);
        verify(extensionMapper).toExtensionAttributes(request);
        verify(graphClient.users()).post(any(User.class));
    }

    @Test
    void testCreateUserAlreadyExists() {
        // given
        UserRequest request = UserRequest.builder()
                .email("existing@qcell.com")
                .displayName("Existing User")
                .accountEnabled(true)
                .build();

        when(extensionMapper.toExtensionAttributes(request)).thenReturn(new HashMap<>());
        when(graphClient.users()).thenReturn(usersRequestBuilder);
        when(usersRequestBuilder.post(any(User.class)))
                .thenThrow(new RuntimeException("Error 409: User already exists"));

        // when/then
        assertThrows(UserAlreadyExistsException.class, () -> service.createUser(request));
    }

    @Test
    void testGetUserByIdSuccess() {
        // given
        String userId = "user-123";
        User user = new User();
        user.setId(userId);
        user.setUserPrincipalName("test@qcell.com");
        user.setMail("test@qcell.com");
        user.setDisplayName("Test User");
        user.setAccountEnabled(true);

        when(graphClient.users()).thenReturn(usersRequestBuilder);
        when(usersRequestBuilder.byUserId(userId)).thenReturn(userItemRequestBuilder);
        when(userItemRequestBuilder.get()).thenReturn(user);

        // when
        UserResponse response = service.getUserById(userId);

        // then
        assertNotNull(response);
        assertEquals(userId, response.getId());
        assertEquals("test@qcell.com", response.getEmail());

        verify(userItemRequestBuilder).get();
    }

    @Test
    void testGetUserByIdNotFound() {
        // given
        String userId = "non-existent";

        when(graphClient.users()).thenReturn(usersRequestBuilder);
        when(usersRequestBuilder.byUserId(userId)).thenReturn(userItemRequestBuilder);
        when(userItemRequestBuilder.get())
                .thenThrow(new RuntimeException("Error 404: User not found"));

        // when/then
        assertThrows(UserNotFoundException.class, () -> service.getUserById(userId));
    }

    @Test
    void testUpdateUserSuccess() {
        // given
        String userId = "user-123";
        UserRequest request = UserRequest.builder()
                .email("test@qcell.com")
                .displayName("Updated Name")
                .accountEnabled(false)
                .build();

        User updatedUser = new User();
        updatedUser.setId(userId);
        updatedUser.setUserPrincipalName("test@qcell.com");
        updatedUser.setMail("test@qcell.com");
        updatedUser.setDisplayName("Updated Name");
        updatedUser.setAccountEnabled(false);

        when(extensionMapper.toExtensionAttributes(request)).thenReturn(new HashMap<>());
        when(graphClient.users()).thenReturn(usersRequestBuilder);
        when(usersRequestBuilder.byUserId(userId)).thenReturn(userItemRequestBuilder);
        doNothing().when(userItemRequestBuilder).patch(any(User.class));
        when(userItemRequestBuilder.get()).thenReturn(updatedUser);

        // when
        UserResponse response = service.updateUser(userId, request);

        // then
        assertNotNull(response);
        assertEquals("Updated Name", response.getDisplayName());
        assertFalse(response.getAccountEnabled());

        verify(userItemRequestBuilder).patch(any(User.class));
    }

    @Test
    void testDeleteUserSuccess() {
        // given
        String userId = "user-123";

        when(graphClient.users()).thenReturn(usersRequestBuilder);
        when(usersRequestBuilder.byUserId(userId)).thenReturn(userItemRequestBuilder);
        doNothing().when(userItemRequestBuilder).delete();
        when(graphClient.directory()).thenReturn(directoryRequestBuilder);
        when(directoryRequestBuilder.deletedItems()).thenReturn(deletedItemsRequestBuilder);
        when(deletedItemsRequestBuilder.byDirectoryObjectId(userId)).thenReturn(directoryObjectItemRequestBuilder);
        doNothing().when(directoryObjectItemRequestBuilder).delete();

        // when
        service.deleteUser(userId);

        // then
        verify(userItemRequestBuilder).delete();
        verify(directoryObjectItemRequestBuilder).delete();
    }

    @Test
    void testDeleteUserNotFound() {
        // given
        String userId = "non-existent";

        when(graphClient.users()).thenReturn(usersRequestBuilder);
        when(usersRequestBuilder.byUserId(userId)).thenReturn(userItemRequestBuilder);
        doThrow(new TestApiException(404, "User not found"))
                .when(userItemRequestBuilder).delete();

        // when/then
        assertThrows(UserNotFoundException.class, () -> service.deleteUser(userId));
    }

    @Test
    void testDeleteUserTreatsPermanentDelete404AsSuccess() {
        // given
        String userId = "user-123";

        when(graphClient.users()).thenReturn(usersRequestBuilder);
        when(usersRequestBuilder.byUserId(userId)).thenReturn(userItemRequestBuilder);
        doNothing().when(userItemRequestBuilder).delete();

        when(graphClient.directory()).thenReturn(directoryRequestBuilder);
        when(directoryRequestBuilder.deletedItems()).thenReturn(deletedItemsRequestBuilder);
        when(deletedItemsRequestBuilder.byDirectoryObjectId(userId)).thenReturn(directoryObjectItemRequestBuilder);
        doThrow(new TestApiException(404, "Deleted item not found"))
                .when(directoryObjectItemRequestBuilder).delete();

        // when/then
        assertDoesNotThrow(() -> service.deleteUser(userId));
        verify(userItemRequestBuilder).delete();
        verify(directoryObjectItemRequestBuilder).delete();
    }

    private static final class TestApiException extends ApiException {
        private TestApiException(int statusCode, String message) {
            super(message);
            setResponseStatusCode(statusCode);
        }
    }
}

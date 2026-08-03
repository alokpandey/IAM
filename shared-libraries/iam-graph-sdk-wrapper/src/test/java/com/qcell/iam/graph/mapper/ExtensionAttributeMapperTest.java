/**
 * qcell
 * unit tests for extension attribute mapper
 */
package com.qcell.iam.graph.mapper;

import com.qcell.iam.common.dto.UserRequest;
import com.qcell.iam.common.dto.UserResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * tests extension attribute mapping functionality.
 * 
 * @since 1.0.0
 */
class ExtensionAttributeMapperTest {

    private ExtensionAttributeMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new ExtensionAttributeMapper();
        ReflectionTestUtils.setField(mapper, "extensionAppId", "12345678-1234-1234-1234-123456789012");
    }

    @Test
    void testToExtensionAttributesWithAllFields() {
        // given
        Map<String, String> extensionAttrs = new HashMap<>();
        extensionAttrs.put("employeeId", "EMP001");
        extensionAttrs.put("department", "Engineering");
        extensionAttrs.put("manager", "manager@qcell.com");
        extensionAttrs.put("costCenter", "CC-100");

        UserRequest request = UserRequest.builder()
                .email("test@qcell.com")
                .displayName("Test User")
                .accountEnabled(true)
                .build();

        // when
        Map<String, Object> extensions = mapper.toExtensionAttributes(request);

        // then
        assertEquals(4, extensions.size());
        assertEquals("EMP001", extensions.get("extension_123456781234123412341234567890_employeeId"));
        assertEquals("Engineering", extensions.get("extension_123456781234123412341234567890_department"));
        assertEquals("manager@qcell.com", extensions.get("extension_123456781234123412341234567890_manager"));
        assertEquals("CC-100", extensions.get("extension_123456781234123412341234567890_costCenter"));
    }

    @Test
    void testToExtensionAttributesWithPartialFields() {
        // given
        Map<String, String> extensionAttrs = new HashMap<>();
        extensionAttrs.put("employeeId", "EMP001");
        extensionAttrs.put("department", "Engineering");

        UserRequest request = UserRequest.builder()
                .email("test@qcell.com")
                .displayName("Test User")
                .accountEnabled(true)
                .build();

        // when
        Map<String, Object> extensions = mapper.toExtensionAttributes(request);

        // then
        assertEquals(2, extensions.size());
        assertTrue(extensions.containsKey("extension_123456781234123412341234567890_employeeId"));
        assertTrue(extensions.containsKey("extension_123456781234123412341234567890_department"));
        assertFalse(extensions.containsKey("extension_123456781234123412341234567890_manager"));
        assertFalse(extensions.containsKey("extension_123456781234123412341234567890_costCenter"));
    }

    @Test
    void testToExtensionAttributesWithNoCustomFields() {
        // given
        UserRequest request = UserRequest.builder()
                .email("test@qcell.com")
                .displayName("Test User")
                .accountEnabled(true)
                .build();

        // when
        Map<String, Object> extensions = mapper.toExtensionAttributes(request);

        // then
        assertTrue(extensions.isEmpty());
    }

    @Test
    void testFromExtensionAttributesWithAllFields() {
        // given
        Map<String, Object> extensions = new HashMap<>();
        extensions.put("extension_123456781234123412341234567890_employeeId", "EMP001");
        extensions.put("extension_123456781234123412341234567890_department", "Engineering");
        extensions.put("extension_123456781234123412341234567890_manager", "manager@qcell.com");
        extensions.put("extension_123456781234123412341234567890_costCenter", "CC-100");

        UserResponse response = new UserResponse();

        // when
        mapper.fromExtensionAttributes(extensions, response);

        // then
        assertNotNull(response.getExtensionAttributes());
        assertEquals(4, response.getExtensionAttributes().size());
        assertEquals("EMP001", response.getExtensionAttributes().get("employeeId"));
        assertEquals("Engineering", response.getExtensionAttributes().get("department"));
        assertEquals("manager@qcell.com", response.getExtensionAttributes().get("manager"));
        assertEquals("CC-100", response.getExtensionAttributes().get("costCenter"));
    }

    @Test
    void testFromExtensionAttributesWithEmptyMap() {
        // given
        Map<String, Object> extensions = new HashMap<>();
        UserResponse response = new UserResponse();

        // when
        mapper.fromExtensionAttributes(extensions, response);

        // then
        assertNull(response.getExtensionAttributes());
    }

    @Test
    void testFromExtensionAttributesWithNullMap() {
        // given
        UserResponse response = new UserResponse();

        // when
        mapper.fromExtensionAttributes(null, response);

        // then
        assertNull(response.getExtensionAttributes());
    }

    @Test
    void testIsConfiguredWhenAppIdIsSet() {
        // when
        boolean configured = mapper.isConfigured();

        // then
        assertTrue(configured);
    }

    @Test
    void testIsConfiguredWhenAppIdIsNotSet() {
        // given
        ReflectionTestUtils.setField(mapper, "extensionAppId", "");

        // when
        boolean configured = mapper.isConfigured();

        // then
        assertFalse(configured);
    }
}


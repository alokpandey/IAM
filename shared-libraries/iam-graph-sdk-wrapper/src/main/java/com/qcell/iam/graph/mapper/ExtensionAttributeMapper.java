/**
 * qcell
 * mapper for azure ad extension attributes
 */
package com.qcell.iam.graph.mapper;

import com.qcell.iam.common.dto.UserRequest;
import com.qcell.iam.common.dto.UserResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * maps custom extension attributes between dtos and azure ad user objects.
 * handles extension attribute naming conventions and type conversions.
 * 
 * @since 1.0.0
 */
@Slf4j
@Component
public class ExtensionAttributeMapper {

    @Value("${azure.ad.extension-app-id:}")
    private String extensionAppId;

    /**
     * maps user request to azure ad extension attributes.
     * note: extension attributes removed from UserRequest DTO - returns empty map.
     *
     * @param request user request
     * @return empty map (extension attributes no longer supported in DTO)
     */
    public Map<String, Object> toExtensionAttributes(UserRequest request) {
        // extension attributes removed from fabric schema and DTO
        return new HashMap<>();
    }

    /**
     * maps azure ad extension attributes to user response.
     * extracts custom fields from extension attributes.
     *
     * @param extensionAttributes map of extension attributes from azure ad
     * @param response user response to populate
     */
    public void fromExtensionAttributes(Map<String, Object> extensionAttributes, UserResponse response) {
        if (extensionAttributes == null || extensionAttributes.isEmpty()) {
            return;
        }

        Map<String, String> responseExtensions = new HashMap<>();

        // extract extension attributes and convert to simple map
        extensionAttributes.forEach((key, value) -> {
            if (key.startsWith("extension_") && value != null) {
                // extract simple attribute name from full extension attribute name
                String simpleKey = extractSimpleAttributeName(key);
                // map customerId to tenantId for consistency
                if ("customerId".equals(simpleKey)) {
                    simpleKey = "tenantId";
                }
                responseExtensions.put(simpleKey, value.toString());
            }
        });

        if (!responseExtensions.isEmpty()) {
            response.setExtensionAttributes(responseExtensions);
        }

        log.debug("extracted {} extension attributes to user response", responseExtensions.size());
    }

    /**
     * extracts simple attribute name from full extension attribute name.
     * format: extension_{appId}_{attributeName} -> attributeName
     *
     * @param fullName full extension attribute name
     * @return simple attribute name
     */
    private String extractSimpleAttributeName(String fullName) {
        if (fullName.startsWith("extension_")) {
            int lastUnderscore = fullName.lastIndexOf('_');
            if (lastUnderscore > 10) {
                return fullName.substring(lastUnderscore + 1);
            }
        }
        return fullName;
    }

    /**
     * gets the full extension attribute name with app id prefix.
     * format: extension_{appId}_{attributeName}
     * 
     * @param attributeName simple attribute name
     * @return full extension attribute name
     */
    private String getExtensionAttributeName(String attributeName) {
        if (extensionAppId == null || extensionAppId.isBlank()) {
            // fallback to simple name if extension app id not configured
            return attributeName;
        }
        
        // remove hyphens from app id as per azure ad requirements
        String cleanAppId = extensionAppId.replace("-", "");
        return String.format("extension_%s_%s", cleanAppId, attributeName);
    }

    /**
     * validates extension attribute configuration.
     * 
     * @return true if extension attributes are properly configured
     */
    public boolean isConfigured() {
        return extensionAppId != null && !extensionAppId.isBlank();
    }
}


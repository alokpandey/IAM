# Extension Attribute Client ID Source - Complete Flow

## Summary

**Question**: Where does IAM get the client ID to set the extension attribute?

**Answer**: The client ID comes from the `AZURE_AD_CLIENT_ID` environment variable, which is injected from Azure Key Vault into the Kubernetes pod.

## Complete Flow Diagram

```
Azure Key Vault
    ↓
    | Secret: azure-ad-client-secret
    | Secret: (other secrets)
    | Environment Variable Mapping: AZURE_AD_CLIENT_ID (from ConfigMap)
    ↓
Kubernetes Secret (via SecretProviderClass)
    ↓
    | iam-service-secrets
    ↓
Kubernetes Pod Environment Variables
    ↓
    | AZURE_AD_CLIENT_ID = "4286302e-5500-4337-9bb4-5c19d463bcb4" (QA)
    | AZURE_AD_CLIENT_ID = "bca3e3f4-473a-49da-9631-6e7b3aba7b4a" (DEV)
    ↓
Spring Boot Application
    ↓
    | application-azure-qa.yml:
    |   azure.ad.extension-app-id: ${AZURE_AD_CLIENT_ID}
    ↓
ExtensionAttributeMapper.java
    ↓
    | @Value("${azure.ad.extension-app-id:}")
    | private String extensionAppId;
    ↓
getExtensionAttributeName("customerId")
    ↓
    | 1. Read extensionAppId = "4286302e-5500-4337-9bb4-5c19d463bcb4"
    | 2. Remove hyphens → "4286302e550043379bb45c19d463bcb4"
    | 3. Format → "extension_4286302e550043379bb45c19d463bcb4_customerId"
    ↓
UserGraphService.updateExtensionAttributes()
    ↓
    | Sets additionalData on Microsoft Graph User object:
    | {
    |   "extension_4286302e550043379bb45c19d463bcb4_customerId": "b018c34a-a6ed-42f9-987c-0b8ba24ac253"
    | }
    ↓
Microsoft Graph API PATCH /users/{userId}
    ↓
Azure AD (CIAM) User Object Updated
```

## Code Flow Step-by-Step

### 1. Configuration (application-azure-qa.yml)

<augment_code_snippet path="src/main/resources/application-azure-qa.yml" mode="EXCERPT">
````yaml
azure:
  ad:
    authentication-mode: MANAGED_IDENTITY
    extension-app-id: ${AZURE_AD_CLIENT_ID}
````
</augment_code_snippet>

**Key Point**: `extension-app-id` is set to `${AZURE_AD_CLIENT_ID}`, which comes from the environment variable.

### 2. Environment Variable Source (Kubernetes ConfigMap)

<augment_code_snippet path="k8s/configmap.yaml" mode="EXCERPT">
````yaml
data:
  AZURE_AD_CLIENT_ID: "bca3e3f4-473a-49da-9631-6e7b3aba7b4a"  # DEV
  # QA would have: "4286302e-5500-4337-9bb4-5c19d463bcb4"
````
</augment_code_snippet>

**Key Point**: The `AZURE_AD_CLIENT_ID` environment variable is set in the Kubernetes ConfigMap for each environment (DEV, QA, PROD).

### 3. Extension Mapper Injection

<augment_code_snippet path="shared-libraries/iam-graph-sdk-wrapper/src/main/java/com/qcell/iam/graph/mapper/ExtensionAttributeMapper.java" mode="EXCERPT">
````java
@Value("${azure.ad.extension-app-id:}")
private String extensionAppId;
````
</augment_code_snippet>

**Key Point**: Spring Boot's `@Value` annotation injects the value from `azure.ad.extension-app-id`, which ultimately comes from `AZURE_AD_CLIENT_ID`.

### 4. Extension Attribute Name Construction

<augment_code_snippet path="shared-libraries/iam-graph-sdk-wrapper/src/main/java/com/qcell/iam/graph/mapper/ExtensionAttributeMapper.java" mode="EXCERPT">
````java
public String getExtensionAttributeName(String attributeName) {
    if (extensionAppId == null || extensionAppId.isBlank()) {
        return attributeName;
    }
    
    // Remove hyphens from app id as per azure ad requirements
    String cleanAppId = extensionAppId.replace("-", "");
    return String.format("extension_%s_%s", cleanAppId, attributeName);
}
````
</augment_code_snippet>

**Key Point**: This method takes the client ID, removes hyphens, and formats it as `extension_{cleanAppId}_{attributeName}`.

### 5. Usage in UserGraphService

<augment_code_snippet path="shared-libraries/iam-graph-sdk-wrapper/src/main/java/com/qcell/iam/graph/service/UserGraphService.java" mode="EXCERPT">
````java
public UserResponse updateExtensionAttributes(String userId, String tenantId) {
    User user = new User();
    
    if (tenantId != null && !tenantId.isEmpty()) {
        Map<String, Object> additionalData = new HashMap<>();
        String extensionAttributeName = extensionMapper.getExtensionAttributeName("customerId");
        additionalData.put(extensionAttributeName, tenantId);
        user.setAdditionalData(additionalData);
        log.info("setting extension attribute {}={} for user {}", extensionAttributeName, tenantId, userId);
    }
    
    // Update via Microsoft Graph API
    graphClient.users().byUserId(userId).patch(user);
    return getUserById(userId);
}
````
</augment_code_snippet>

**Key Point**: The service calls `extensionMapper.getExtensionAttributeName("customerId")` to get the correct attribute name for the current environment.

## Environment-Specific Values

| Environment | AZURE_AD_CLIENT_ID | Extension Attribute Name |
|-------------|--------------------|--------------------------|
| **DEV** | `bca3e3f4-473a-49da-9631-6e7b3aba7b4a` | `extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId` |
| **QA** | `4286302e-5500-4337-9bb4-5c19d463bcb4` | `extension_4286302e550043379bb45c19d463bcb4_customerId` |

## Where AZURE_AD_CLIENT_ID Comes From

### In Kubernetes (QA/DEV/PROD):
1. **ConfigMap** (`k8s/configmap.yaml` or `helios-gitops`) defines the environment variable
2. **Pod** receives the environment variable
3. **Spring Boot** reads it as `${AZURE_AD_CLIENT_ID}`

### In Local Development:
1. **Environment variable** set in your shell or IDE
2. **application-local.yml** or **application-azure-dev.yml.example** provides defaults

## Verification

You can verify the extension attribute name at runtime by checking the logs:

```
[INFO] setting extension attribute extension_4286302e550043379bb45c19d463bcb4_customerId=b018c34a-a6ed-42f9-987c-0b8ba24ac253 for user f40b9502-93c2-40bb-9390-5cb3fbda7772
```

This log line appears when:
- Creating a new user (`POST /users`)
- JIT provisioning a user (`POST /users/{userId}/jit-provision`)
- Updating extension attributes (`updateExtensionAttributes()` method)

## Summary

✅ **Client ID Source**: `AZURE_AD_CLIENT_ID` environment variable  
✅ **Configured In**: Kubernetes ConfigMap (per environment)  
✅ **Injected Via**: Spring Boot `@Value` → `azure.ad.extension-app-id`  
✅ **Used By**: `ExtensionAttributeMapper.getExtensionAttributeName()`  
✅ **Result**: Correct extension attribute name for each environment


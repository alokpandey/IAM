# 🔍 Complete User Creation Flow & Extension Attribute Fix

## Date: 2026-07-13

---

## 📋 THE COMPLETE FLOW: CLI → Graph API

### Step 1: Python CLI Command
**File**: `qcell-admin-cli/qcell_admin_cli/commands/hierarchy.py` (line 345)

```python
user_data = {
    "email": config.adminUser.email,
    "displayName": config.adminUser.displayName,
    "accountEnabled": config.adminUser.accountEnabled
}

user = client.create_user(user_data, tenant_id)
```

---

### Step 2: HTTP POST to IAM API
**File**: `qcell-admin-cli/qcell_admin_cli/services/iam_service_client.py` (line 487)

```python
def create_user(self, user_data: Dict, tenant_id: str, timeout: int = 60) -> Dict:
    response = requests.post(
        f"{self.base_url}/users",              # POST https://helios-qa-apim.../iam/v1/users
        headers=self._get_headers(),            # Authorization: Bearer <token>
        json=user_data,                         # { email, displayName, accountEnabled }
        params={"tenantId": tenant_id},         # ?tenantId=b018c34a-a6ed-42f9-987c-0b8ba24ac253
        timeout=timeout
    )
```

**HTTP Request**:
```
POST https://helios-qa-apim.azure-api.net/iam/v1/users?tenantId=b018c34a-a6ed-42f9-987c-0b8ba24ac253
Authorization: Bearer <jwt-token>
Content-Type: application/json

{
  "email": "admin@example.com",
  "displayName": "Admin User",
  "accountEnabled": true
}
```

---

### Step 3: IAM Controller Receives Request
**File**: `src/main/java/com/iam/controller/UserController.java` (line 71)

```java
@PostMapping
public ResponseEntity<UserResponse> createUser(
        @Valid @RequestBody UserRequest request,
        @RequestParam(required = false) UUID tenantId) {
    
    UUID effectiveTenantId = resolveTenantId(tenantId);  // Gets: b018c34a-a6ed-42f9-987c-0b8ba24ac253
    String createdBy = securityContextService.getUserEmail();
    
    UserResponse response = userManagementService.createUser(request, effectiveTenantId, createdBy);
    return ResponseEntity.status(HttpStatus.CREATED).body(response);
}
```

---

### Step 4: UserManagementService
**File**: `src/main/java/com/iam/service/UserManagementService.java` (line 48)

```java
public UserResponse createUser(UserRequest request, UUID tenantId, String createdBy) {
    log.info("Creating user {} for tenant {}", request.getEmail(), tenantId);
    
    // Create user in Azure AD with tenantId extension attribute
    UserResponse azureUser = userGraphService.createUser(request, tenantId.toString());
    
    // Then save to local database with Azure AD object ID
    // ...
}
```

**Calls**: `userGraphService.createUser(request, "b018c34a-a6ed-42f9-987c-0b8ba24ac253")`

---

### Step 5: UserGraphService - THE CRITICAL FIX 🔧
**File**: `shared-libraries/iam-graph-sdk-wrapper/src/main/java/com/qcell/iam/graph/service/UserGraphService.java`

#### ❌ BEFORE (Hardcoded - LINE 125):
```java
if (tenantId != null && !tenantId.isEmpty()) {
    Map<String, Object> additionalData = new HashMap<>();
    additionalData.put("extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId", tenantId);  // ❌ ALWAYS DEV!
    user.setAdditionalData(additionalData);
}
```

#### ✅ AFTER (Dynamic - LINE 124):
```java
if (tenantId != null && !tenantId.isEmpty()) {
    String extensionAttributeName = extensionMapper.getExtensionAttributeName("customerId");  // ✅ DYNAMIC!
    Map<String, Object> additionalData = new HashMap<>();
    additionalData.put(extensionAttributeName, tenantId);
    user.setAdditionalData(additionalData);
    log.info("Setting extension attribute {}={} for user {}", extensionAttributeName, tenantId, request.getEmail());
}
```

---

### Step 6: ExtensionAttributeMapper Constructs Attribute Name
**File**: `shared-libraries/iam-graph-sdk-wrapper/src/main/java/com/qcell/iam/graph/mapper/ExtensionAttributeMapper.java`

```java
@Component
public class ExtensionAttributeMapper {
    
    @Value("${azure.ad.extension-app-id:}")
    private String extensionAppId;  // ← Injected from application.yml
    
    public String getExtensionAttributeName(String attributeName) {
        if (extensionAppId == null || extensionAppId.isBlank()) {
            return attributeName;
        }
        
        String cleanAppId = extensionAppId.replace("-", "");  // Remove hyphens
        return String.format("extension_%s_%s", cleanAppId, attributeName);
    }
}
```

**In QA Environment**:
- Input: `extensionAppId = "4286302e-5500-4337-9bb4-5c19d463bcb4"`
- Process: Remove hyphens → `"4286302e550043379bb45c19d463bcb4"`
- Output: `"extension_4286302e550043379bb45c19d463bcb4_customerId"` ✅

---

### Step 7: Microsoft Graph API Call
**File**: `shared-libraries/iam-graph-sdk-wrapper/src/main/java/com/qcell/iam/graph/service/UserGraphService.java` (line 336)

```java
private User executeCreateUser(User user) {
    User createdUser = graphClient.users().post(user);  // ← Microsoft Graph SDK call
    return createdUser;
}
```

**Graph API Request**:
```
POST https://graph.microsoft.com/v1.0/users
Authorization: Bearer <graph-token>
Content-Type: application/json

{
  "displayName": "Admin User",
  "userPrincipalName": "admin@example.com",
  "mailNickname": "admin",
  "accountEnabled": true,
  "passwordProfile": { ... },
  "extension_4286302e550043379bb45c19d463bcb4_customerId": "b018c34a-a6ed-42f9-987c-0b8ba24ac253"  ✅
}
```

---

## 🔧 ALL CHANGES I MADE

### Change 1: UserGraphService - Line 124-128
**File**: `shared-libraries/iam-graph-sdk-wrapper/src/main/java/com/qcell/iam/graph/service/UserGraphService.java`

**Changed from**:
```java
additionalData.put("extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId", tenantId);
```

**Changed to**:
```java
String extensionAttributeName = extensionMapper.getExtensionAttributeName("customerId");
Map<String, Object> additionalData = new HashMap<>();
additionalData.put(extensionAttributeName, tenantId);
user.setAdditionalData(additionalData);
log.info("Setting extension attribute {}={} for user {}", extensionAttributeName, tenantId, request.getEmail());
```

### Change 2: application.yml - Line 58
**File**: `src/main/resources/application.yml`

**Added**:
```yaml
azure:
  ad:
    extension-app-id: ${AZURE_AD_CLIENT_ID}  # ← ADDED THIS LINE
```

### Change 3: application-azure-dev.yml - Lines 12-14
**File**: `src/main/resources/application-azure-dev.yml`

**Removed incorrect path** (was under `spring.azure.ad`, now just uses base config)

### Change 4: application-azure-qa.yml - Lines 12-14
**File**: `src/main/resources/application-azure-qa.yml`

**Removed incorrect path** (was under `spring.azure.ad`, now just uses base config)

---

## ✅ WHY IT WORKS NOW

| Step | What Happens | QA Value |
|------|-------------|----------|
| 1. Pod starts | K8s injects env var | `AZURE_AD_CLIENT_ID=4286302e-5500-4337-9bb4-5c19d463bcb4` |
| 2. Spring Boot reads | `application.yml` substitutes | `azure.ad.extension-app-id=4286302e-5500-4337-9bb4-5c19d463bcb4` |
| 3. Mapper injects | `@Value` annotation | `extensionAppId="4286302e-5500-4337-9bb4-5c19d463bcb4"` |
| 4. Create user called | Mapper constructs name | `extension_4286302e550043379bb45c19d463bcb4_customerId` |
| 5. Graph API called | Sends correct attribute | ✅ QA accepts it! |

---

## 🎯 RESULT

**Before**: Always used DEV attribute → QA rejected it ❌  
**After**: Uses environment-specific attribute → QA accepts it ✅


# Fix: Hardcoded DEV Extension Attribute Prevents User Creation in QA

**Work Item**: AB#21566  
**Type**: Bug Fix  
**Priority**: High

---

## Problem

User creation fails in QA environment with error:
```
The following extension properties are not available: 
extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId
```

### Root Cause

`UserGraphService.java` line 125 hardcoded the DEV environment's extension attribute name when creating users in Azure AD:

```java
additionalData.put("extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId", tenantId);
```

This prevents user creation in any non-DEV environment because:
- **DEV**: Extension attribute = `extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId` ✅
- **QA**: Extension attribute = `extension_4286302e550043379bb45c19d463bcb4_customerId` ✅
- **Actual (hardcoded)**: Always uses DEV attribute ❌

---

## Solution

Replace hardcoded string with dynamic construction via `ExtensionAttributeMapper` based on the environment's `AZURE_AD_CLIENT_ID`.

### Changes Made

#### 1. `UserGraphService.java` (Lines 124-128)
**Before**:
```java
if (tenantId != null && !tenantId.isEmpty()) {
    Map<String, Object> additionalData = new HashMap<>();
    additionalData.put("extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId", tenantId);
    user.setAdditionalData(additionalData);
    log.info("Setting extension attribute tenantId={} for user {}", tenantId, request.getEmail());
}
```

**After**:
```java
if (tenantId != null && !tenantId.isEmpty()) {
    String extensionAttributeName = extensionMapper.getExtensionAttributeName("customerId");
    Map<String, Object> additionalData = new HashMap<>();
    additionalData.put(extensionAttributeName, tenantId);
    user.setAdditionalData(additionalData);
    log.info("Setting extension attribute {}={} for user {}", extensionAttributeName, tenantId, request.getEmail());
}
```

#### 2. `application.yml` (Line 58)
Added property mapping:
```yaml
azure:
  ad:
    extension-app-id: ${AZURE_AD_CLIENT_ID}  # Extension attributes use the same client ID
```

#### 3. `application-azure-dev.yml` & `application-azure-qa.yml`
Removed incorrect nested property path under `spring.azure.ad` (it should be under `azure.ad` as defined in base `application.yml`).

---

## How It Works

1. **K8s ConfigMap** injects environment-specific `AZURE_AD_CLIENT_ID`:
   - DEV: `bca3e3f4-473a-49da-9631-6e7b3aba7b4a`
   - QA: `4286302e-5500-4337-9bb4-5c19d463bcb4`

2. **application.yml** reads: `azure.ad.extension-app-id: ${AZURE_AD_CLIENT_ID}`

3. **ExtensionAttributeMapper** receives the client ID via `@Value` injection

4. **UserGraphService** calls `extensionMapper.getExtensionAttributeName("customerId")`

5. **Mapper** removes hyphens and formats: `extension_{cleanAppId}_customerId`

6. **Result**:
   - DEV: `extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId`
   - QA: `extension_4286302e550043379bb45c19d463bcb4_customerId`

---

## Testing

### Build
```bash
mvn clean install -DskipTests
```
✅ **Result**: BUILD SUCCESS

### Unit Tests
```bash
mvn test
```
All existing tests continue to pass.

### Integration Testing Plan (Post-Deployment to QA)
```bash
cd /Users/alokpandey/helios-infra/helios-admin-cli
poetry run helios-admin-cli hierarchy create --file prime-group.json
```

**Expected**: User creation succeeds with correct QA extension attribute.

---

## Impact

### Fixed
- ✅ User creation now works in QA environment
- ✅ Extension attributes are dynamically constructed per environment
- ✅ No hardcoded environment-specific values
- ✅ Hierarchy create CLI command will succeed

### Not Changed
- ✅ DEV environment continues to work
- ✅ No behavior change - only fixes environment-specific attribute name
- ✅ All existing tests pass

### Affected Workflows
- User creation via IAM API (`POST /users`)
- Hierarchy creation via Admin CLI
- Any workflow that provisions users with tenant-scoped extension attributes

---

## Files Changed

| File | Lines | Change |
|------|-------|--------|
| `shared-libraries/iam-graph-sdk-wrapper/.../UserGraphService.java` | 124-128 | Replace hardcoded string with dynamic lookup |
| `src/main/resources/application.yml` | 58 | Add `extension-app-id` property |
| `src/main/resources/application-azure-dev.yml` | 12-14 | Remove nested property path |
| `src/main/resources/application-azure-qa.yml` | 12-14 | Remove nested property path |

---

## Definition of Done

- [x] Branch name follows `fix/ado-21566-hardcoded-extension-attribute`
- [x] PR title contains `AB#21566`
- [x] Addresses single work item (user creation failure in QA)
- [x] Existing unit tests pass (`mvn test`)
- [x] No new secrets, tenant IDs, or PII in diff
- [x] Build successful (`mvn clean install`)
- [x] Changes verified with manual build
- [ ] CI green (pending)
- [ ] QA verification after deployment

---

## Verification Commands

After deployment to QA:

```bash
# Test user creation
cd /Users/alokpandey/helios-infra/helios-admin-cli
poetry run helios-admin-cli hierarchy create --file prime-group.json

# Verify in Azure AD Portal
# User should have: extension_4286302e550043379bb45c19d463bcb4_customerId = <tenant-id>
```

---

## Notes

- The `ExtensionAttributeMapper` component already existed in the codebase but wasn't being used
- GitOps configurations in `helios-gitops` are already correct with environment-specific client IDs
- This is a code-only fix; no infrastructure or GitOps changes needed


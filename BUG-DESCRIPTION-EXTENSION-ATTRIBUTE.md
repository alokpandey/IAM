# 🐛 Bug Description: Hardcoded DEV Extension Attribute Prevents User Creation in QA

## Title
**User creation fails in QA environment due to hardcoded DEV extension attribute**

## Type
🐛 Bug / Defect

## Priority
**High** - Blocking QA environment testing and user provisioning

## Affected Environment
- ✅ **DEV**: Works (extension attribute matches hardcoded value)
- ❌ **QA**: Fails (extension attribute does not exist in QA tenant)
- ❌ **PROD**: Will fail (not yet deployed)

---

## Summary
The IAM service's `UserGraphService` has a hardcoded DEV environment extension attribute name (`extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId`) when creating users in Azure AD. This prevents user creation in QA and any other environment because the extension attribute format must match the environment-specific Client ID.

---

## Steps to Reproduce

1. **Environment**: QA environment with Azure AD External Tenant
2. **Run**: Execute hierarchy create command via `helios-admin-cli`
   ```bash
   poetry run helios-admin-cli hierarchy create --file prime-group.json
   ```
3. **Observe**: User creation fails with error:
   ```
   Error: Failed to create user: Failed to create user in Azure AD: 
   failed to create user: The following extension properties are not available: 
   extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId.
   ```

---

## Root Cause

**File**: `shared-libraries/iam-graph-sdk-wrapper/src/main/java/com/qcell/iam/graph/service/UserGraphService.java`

**Line 125** (hardcoded):
```java
additionalData.put("extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId", tenantId);
```

This hardcodes the DEV environment's Client ID (`bca3e3f4-473a-49da-9631-6e7b3aba7b4a`) into the extension attribute name.

### Why It Fails in QA:
- **DEV Client ID**: `bca3e3f4-473a-49da-9631-6e7b3aba7b4a`
  - Extension attribute: `extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId` ✅
- **QA Client ID**: `4286302e-5500-4337-9bb4-5c19d463bcb4`
  - Expected extension attribute: `extension_4286302e550043379bb45c19d463bcb4_customerId` ✅
  - Actual (hardcoded): `extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId` ❌

Azure AD rejects the request because the extension attribute does not exist in the QA tenant.

---

## Expected Behavior

The extension attribute name should be **dynamically constructed** based on the environment-specific `AZURE_AD_CLIENT_ID` environment variable:

- **DEV**: Uses `extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId`
- **QA**: Uses `extension_4286302e550043379bb45c19d463bcb4_customerId`
- **PROD**: Uses the PROD Client ID's extension attribute

---

## Actual Behavior

All environments attempt to use the hardcoded DEV extension attribute, causing failures in QA and any non-DEV environment.

---

## Impact

### Severity: **High**

- ❌ **Blocks QA Testing**: Cannot create users in QA environment
- ❌ **Blocks Customer Onboarding**: Hierarchy creation workflow is broken
- ❌ **Production Risk**: Will fail in production if deployed as-is
- ✅ **DEV Still Works**: DEV environment unaffected (coincidentally uses the hardcoded value)

### Affected Components:
- User creation via IAM API (`POST /users`)
- Hierarchy creation via Admin CLI
- Any workflow that provisions users with tenant-scoped extension attributes

---

## Proposed Solution

### Changes Required:

1. **Update `UserGraphService.java`** (Line 124-128)
   - Replace hardcoded string with dynamic lookup via `ExtensionAttributeMapper`
   
2. **Update `application.yml`** (Line 58)
   - Add `extension-app-id: ${AZURE_AD_CLIENT_ID}` property mapping

3. **Remove incorrect YAML paths** in profile files
   - `application-azure-dev.yml`: Remove nested `spring.azure.ad.extension-app-id`
   - `application-azure-qa.yml`: Remove nested `spring.azure.ad.extension-app-id`

### Technical Approach:
Use the existing `ExtensionAttributeMapper` component that already exists in the codebase to dynamically construct the attribute name based on the environment's Client ID.

**Before**:
```java
additionalData.put("extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId", tenantId);
```

**After**:
```java
String extensionAttributeName = extensionMapper.getExtensionAttributeName("customerId");
additionalData.put(extensionAttributeName, tenantId);
log.info("Setting extension attribute {}={} for user {}", extensionAttributeName, tenantId, request.getEmail());
```

---

## Testing Plan

### Unit Tests
- ✅ Existing tests continue to pass
- 🆕 Add test to verify `ExtensionAttributeMapper` is called correctly

### Integration Tests
1. **QA Environment**: Run hierarchy create command and verify users are created successfully
2. **Verify Extension Attribute**: Check Azure AD users have correct QA extension attribute set
3. **End-to-End**: Complete hierarchy creation with admin user and role assignment

### Verification Commands:
```bash
# Run hierarchy create in QA
cd /Users/alokpandey/helios-infra/helios-admin-cli
poetry run helios-admin-cli hierarchy create --file prime-group.json

# Verify in Azure AD (via Graph API or Portal)
# User should have: extension_4286302e550043379bb45c19d463bcb4_customerId = <tenant-id>
```

---

## Files Changed

| File | Change Type | Lines |
|------|-------------|-------|
| `shared-libraries/iam-graph-sdk-wrapper/src/main/java/com/qcell/iam/graph/service/UserGraphService.java` | Modified | 124-128 |
| `src/main/resources/application.yml` | Modified | 58 (added) |
| `src/main/resources/application-azure-dev.yml` | Modified | 12-15 (removed) |
| `src/main/resources/application-azure-qa.yml` | Modified | 12-15 (removed) |

---

## Definition of Done Checklist

- [ ] Code changes implemented and tested locally
- [ ] Unit tests pass
- [ ] Integration tests pass in QA
- [ ] Code review completed
- [ ] PR approved and merged
- [ ] Deployed to QA environment
- [ ] QA verification: Hierarchy create command succeeds
- [ ] QA verification: Users created with correct extension attribute
- [ ] Documentation updated (if needed)
- [ ] ADO work item closed

---

## Additional Context

### Related Work Items
- Prime Group QA setup
- Hierarchy creation CLI workflow

### Environment-Specific Client IDs:
| Environment | Client ID | Extension Attribute Format |
|-------------|-----------|----------------------------|
| **DEV** | `bca3e3f4-473a-49da-9631-6e7b3aba7b4a` | `extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId` |
| **QA** | `4286302e-5500-4337-9bb4-5c19d463bcb4` | `extension_4286302e550043379bb45c19d463bcb4_customerId` |

### GitOps Configuration (Correct):
The Kubernetes ConfigMaps in `helios-gitops` are already correctly configured with environment-specific Client IDs. The bug is only in the Java application code.

---

## Acceptance Criteria

✅ User creation succeeds in QA environment  
✅ Extension attribute is dynamically constructed based on environment  
✅ DEV environment continues to work  
✅ No hardcoded environment-specific values remain in the code  
✅ Hierarchy create command completes successfully in QA  

---

## Copy-Paste for ADO

**Title**: User creation fails in QA due to hardcoded DEV extension attribute

**Description**: 
```
The IAM service's UserGraphService hardcodes the DEV extension attribute name when creating users in Azure AD, preventing user creation in QA and other environments.

Error in QA:
"The following extension properties are not available: extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId"

Root cause: Line 125 in UserGraphService.java hardcodes DEV Client ID instead of using environment-specific value.

Impact: Blocks QA testing and user provisioning workflows.

Solution: Use ExtensionAttributeMapper to dynamically construct attribute name based on environment's AZURE_AD_CLIENT_ID.
```

**Acceptance Criteria**:
```
- User creation succeeds in QA environment
- Extension attribute dynamically constructed per environment
- DEV environment continues to work
- Hierarchy create command succeeds in QA
```

**Priority**: High  
**Type**: Bug  
**Component**: IAM Service / User Management


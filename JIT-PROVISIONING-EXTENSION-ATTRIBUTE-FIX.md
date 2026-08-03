# JIT Provisioning Extension Attribute Fix

## Problem Statement

The JIT (Just-In-Time) provisioning endpoint `POST /users/{userId}/jit-provision` was only creating user records in the local IAM database but **was not setting the `customerId` extension attribute in Azure AD (CIAM)**. This would result in JWT tokens missing the `extn.customerId` claim for JIT-provisioned users, breaking tenant isolation.

## Root Cause

The `jitProvisionUser` method in `UserManagementService` was only performing database operations without calling Microsoft Graph API to update the user's extension attributes in Azure AD.

## Solution

### Changes Made

#### 1. Added `updateExtensionAttributes` Method in `UserGraphService`

**File**: `shared-libraries/iam-graph-sdk-wrapper/src/main/java/com/qcell/iam/graph/service/UserGraphService.java`

**New Method**:
```java
public UserResponse updateExtensionAttributes(String userId, String tenantId)
```

**What it does**:
- Takes a user ID and tenant ID
- Uses the `ExtensionAttributeMapper` to dynamically construct the correct extension attribute name based on the configured `extension-app-id`
- Updates the user in Azure AD with the extension attribute
- Returns the updated user response

**Key Features**:
- **Environment-agnostic**: Uses `extensionMapper.getExtensionAttributeName("customerId")` instead of hardcoded attribute names
- **Works in DEV and QA**: Automatically uses the correct extension attribute based on configuration
  - DEV: `extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId`
  - QA: `extension_4286302e550043379bb45c19d463bcb4_customerId`

#### 2. Updated `jitProvisionUser` Method in `UserManagementService`

**File**: `src/main/java/com/iam/service/UserManagementService.java`

**Changes**:
- Added Step 1: Call `userGraphService.updateExtensionAttributes()` to set the extension attribute in Azure AD
- Step 2: Create user in local database (existing logic)
- Enhanced audit logging to track extension attribute sync

**Flow**:
```
1. Check if user already exists in IAM → return if yes
2. Update extension attributes in Azure AD (NEW)
3. Create user record in local database
4. Log audit events
```

#### 3. Made `getExtensionAttributeName` Public in `ExtensionAttributeMapper`

**File**: `shared-libraries/iam-graph-sdk-wrapper/src/main/java/com/qcell/iam/graph/mapper/ExtensionAttributeMapper.java`

**Change**: Changed visibility from `private` to `public` so `UserGraphService` can use it.

## Configuration Requirements

The extension attribute name is dynamically constructed using the `azure.ad.extension-app-id` configuration property:

**DEV Environment** (`application-azure-dev.yml`):
```yaml
azure:
  ad:
    extension-app-id: bca3e3f4-473a-49da-9631-6e7b3aba7b4a
```

**QA Environment** (`application-azure-qa.yml`):
```yaml
azure:
  ad:
    extension-app-id: 4286302e-5500-4337-9bb4-5c19d463bcb4
```

## API Endpoint Behavior

### `POST /users/{userId}/jit-provision`

**Request**:
```json
{
  "email": "user@example.com",
  "displayName": "John Doe",
  "accountEnabled": true
}
```

**Query Parameter**: `tenantId` (UUID) - The tenant to associate the user with

**What it does now**:
1. ✅ Checks if user already exists in IAM database
2. ✅ **Updates the `customerId` extension attribute in Azure AD** (NEW)
3. ✅ Creates user record in IAM database
4. ✅ Logs audit events

**Result**:
- User is registered in IAM database with `tenantId`
- User in Azure AD has `extension_{appId}_customerId` set to the `tenantId`
- Future JWT tokens for this user will include `extn.customerId` claim

## Testing

### Prerequisites
- User must already exist in the external Azure AD tenant
- You need the user's Azure AD Object ID (UUID)
- You need a valid service principal token with `iam.user.create` permission

### Example Test Call

```bash
# Get SP token
ACCESS_TOKEN=$(curl -s -X POST \
  "https://login.microsoftonline.com/f31dc09f-b3a3-4fe5-92bd-f91499994fc4/oauth2/v2.0/token" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "client_id=4286302e-5500-4337-9bb4-5c19d463bcb4" \
  -d "client_secret=$CLIENT_SECRET" \
  -d "scope=api://4286302e-5500-4337-9bb4-5c19d463bcb4/.default" \
  -d "grant_type=client_credentials" | jq -r '.access_token')

# Call JIT endpoint
curl -X POST "https://helios-qa-apim.azure-api.net/iam/v1/users/{userId}/jit-provision?tenantId=b018c34a-a6ed-42f9-987c-0b8ba24ac253" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "email": "john.doe@example.com",
    "displayName": "John Doe",
    "accountEnabled": true
  }'
```

## Verification

After calling the JIT endpoint, verify the extension attribute was set:

```bash
# Get user from Azure AD and check extension attribute
az rest --method GET \
  --url "https://graph.microsoft.com/v1.0/users/{userId}?\$select=id,displayName,extension_4286302e550043379bb45c19d463bcb4_customerId"
```

## Impact

- **Before**: JIT-provisioned users would have `extn.customerId` = `null` in their tokens
- **After**: JIT-provisioned users will have `extn.customerId` = `{tenantId}` in their tokens, enabling proper tenant isolation


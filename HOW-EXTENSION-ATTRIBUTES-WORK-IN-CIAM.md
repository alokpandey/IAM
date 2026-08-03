# How Extension Attributes Are Created in heliosexternaldev (CIAM)

## 🎯 Overview

Extension attributes in the **heliosexternaldev** tenant (CIAM/External ID tenant) allow you to store custom data on user objects and include that data in JWT tokens.

**Current Extension Attribute in Use:**
- **Name**: `extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId`
- **Short name in token**: `extn.customerId`
- **Purpose**: Stores the tenant ID (customerId) for multi-tenant user isolation
- **Owner App**: `helios-iam-api-dev` (bca3e3f4-473a-49da-9631-6e7b3aba7b4a)

---

## 📋 How Extension Attributes Are Created

### Step 1: Register the Extension Property on an Application

Extension properties must be "owned" by an Azure AD application. The naming convention is:
```
extension_{appId_without_hyphens}_{propertyName}
```

**For heliosexternaldev:**
```
App ID: bca3e3f4-473a-49da-9631-6e7b3aba7b4a
Property Name: customerId
Full Extension Name: extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId
```

#### Register via Azure CLI:

```bash
# Login to the external tenant
az login --tenant f31dc09f-b3a3-4fe5-92bd-f91499994fc4

# Get the application object ID (not the client ID)
APP_OBJECT_ID=$(az ad app show --id bca3e3f4-473a-49da-9631-6e7b3aba7b4a --query id -o tsv)

# Register the extension property
az rest --method POST \
  --url "https://graph.microsoft.com/v1.0/applications/$APP_OBJECT_ID/extensionProperties" \
  --headers "Content-Type=application/json" \
  --body '{
    "name": "customerId",
    "dataType": "String",
    "targetObjects": ["User"]
  }'
```

#### Verify Extension Property Exists:

```bash
# List all extension properties for the app
az rest --method GET \
  --url "https://graph.microsoft.com/v1.0/applications/$APP_OBJECT_ID/extensionProperties" \
  | jq '.value[] | {name, dataType, targetObjects}'
```

---

### Step 2: Set the Extension Attribute on Users

Once registered, you can set the extension attribute on user objects.

#### Via Azure CLI:

```bash
# Get user object ID
USER_OBJECT_ID=$(az ad user show --id melvin.elizondo@heliosexternaldev.onmicrosoft.com --query id -o tsv)

# Set the extension attribute
az rest --method PATCH \
  --url "https://graph.microsoft.com/v1.0/users/$USER_OBJECT_ID" \
  --headers "Content-Type=application/json" \
  --body '{
    "extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId": "c50e00b9-41aa-4c56-8f61-9b0061617fe3"
  }'
```

#### Via Microsoft Graph SDK (in code):

<augment_code_snippet path="shared-libraries/iam-graph-sdk-wrapper/src/main/java/com/qcell/iam/graph/service/UserGraphService.java" mode="EXCERPT">
```java
// Set extension attribute for tenantId
if (tenantId != null && !tenantId.isEmpty()) {
    Map<String, Object> additionalData = new HashMap<>();
    additionalData.put("extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId", tenantId);
    user.setAdditionalData(additionalData);
    log.info("Setting extension attribute tenantId={} for user {}", tenantId, request.getEmail());
}
```
</augment_code_snippet>

---

### Step 3: Configure Optional Claims to Include in Tokens

To get the extension attribute in JWT tokens, you MUST configure optional claims on the app.

**⚠️ CRITICAL for CIAM: Use the FULL extension attribute name, not the short name!**

#### Create Optional Claims Configuration:

```json
{
  "optionalClaims": {
    "accessToken": [{
      "name": "extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId",
      "source": "user",
      "essential": false,
      "additionalProperties": []
    }],
    "idToken": [{
      "name": "extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId",
      "source": "user",
      "essential": false,
      "additionalProperties": []
    }]
  }
}
```

#### Apply via Azure CLI:

```bash
# Get application object ID
APP_OBJECT_ID=$(az ad app show --id bca3e3f4-473a-49da-9631-6e7b3aba7b4a --query id -o tsv)

# Update optional claims
az rest --method PATCH \
  --url "https://graph.microsoft.com/v1.0/applications/$APP_OBJECT_ID" \
  --headers "Content-Type=application/json" \
  --body '{
    "optionalClaims": {
      "accessToken": [{
        "name": "extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId",
        "source": "user",
        "essential": false,
        "additionalProperties": []
      }],
      "idToken": [{
        "name": "extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId",
        "source": "user",
        "essential": false,
        "additionalProperties": []
      }]
    }
  }'
```

---

## 🔍 Important CIAM-Specific Behaviors

### ✅ What Works in CIAM:

```json
{
  "optionalClaims": {
    "accessToken": [{
      "name": "extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId",  // ✅ FULL name
      "source": "user"
    }]
  }
}
```

**Result in token:** The claim appears as `extn.customerId` (short form)

### ❌ What Doesn't Work in CIAM:

```json
{
  "optionalClaims": {
    "accessToken": [{
      "name": "extn.customerId",  // ❌ SHORT name (doesn't work in CIAM!)
      "source": "user"
    }]
  }
}
```

### 🚨 Critical Property: `api.acceptMappedClaims`

If `api.acceptMappedClaims` is set to `false`, extension attributes will NOT appear in tokens, even with correct optional claims configuration.

**Fix:**
```bash
az rest --method PATCH \
  --url "https://graph.microsoft.com/v1.0/applications/$APP_OBJECT_ID" \
  --headers "Content-Type=application/json" \
  --body '{"api":{"acceptMappedClaims":null}}'
```

---

## 🧪 Testing Extension Attributes

### Get a token and decode it:

```bash
# Get token
TOKEN=$(curl -s -X POST "https://login.microsoftonline.com/f31dc09f-b3a3-4fe5-92bd-f91499994fc4/oauth2/v2.0/token" \
  -d "client_id=bca3e3f4-473a-49da-9631-6e7b3aba7b4a" \
  -d "client_secret=YOUR_SECRET" \
  -d "scope=api://bca3e3f4-473a-49da-9631-6e7b3aba7b4a/.default" \
  -d "grant_type=client_credentials" | jq -r '.access_token')

# Decode the token payload
echo $TOKEN | cut -d'.' -f2 | base64 -D | jq .
```

**Look for:**
```json
{
  "extn.customerId": "c50e00b9-41aa-4c56-8f61-9b0061617fe3"
}
```

---

## 📚 Reference Files

- **`CIAM_EXTENSION_ATTRIBUTE_ISSUE.md`** - Detailed troubleshooting of extension attributes in CIAM
- **`infra-user-story-optional-claims.md`** - Step-by-step guide for configuring optional claims
- **`shared-libraries/iam-graph-sdk-wrapper/src/main/java/com/qcell/iam/graph/service/UserGraphService.java`** - Code that sets extension attributes on users

---

## 🎯 Summary

1. **Register** extension property on application via Graph API
2. **Set** extension attribute value on user objects
3. **Configure** optional claims with FULL extension name (not short name)
4. **Ensure** `api.acceptMappedClaims` is `null` or omitted
5. **Token** will contain claim as `extn.{propertyName}` (short form)


# Infrastructure User Story: Configure Optional Claims for IAM Service

## Story

**As a** Platform Engineer  
**I want to** configure optional claims in the Azure AD External Tenant (CIAM) application registration for the IAM API  
**So that** the IAM service receives the `customerId` claim in JWT tokens for tenant isolation enforcement

---

## Acceptance Criteria

- [ ] Optional claim `extension_<appId_no_hyphens>_customerId` is configured in the application manifest for all environments (dev, qa, prod)
- [ ] The claim appears in JWT tokens issued to users as `extn.customerId`
- [ ] The claim value is correctly populated from the user's custom attribute
- [ ] Changes are applied to the correct Azure AD External Tenant application registration
- [ ] Configuration is documented and reproducible

---

## Background

The IAM service requires a `customerId` claim in JWT tokens to enforce tenant isolation. This claim is stored as a custom extension attribute on user objects in Azure AD External Tenant (CIAM) and must be included in the JWT token via optional claims configuration.

**Key Discovery:** Azure AD CIAM requires the **full extension attribute name** in the manifest configuration, but emits it as the **short form** (`extn.*`) in the actual JWT token.

---

## Technical Details

### Environment Information

| Environment | Tenant Type | Tenant ID | Application Name | Application ID |
|-------------|-------------|-----------|------------------|----------------|
| **Dev** | External (CIAM) | `f31dc09f-b3a3-4fe5-92bd-f91499994fc4` | `helios-iam-api-dev` | `bca3e3f4-473a-49da-9631-6e7b3aba7b4a` |
| **QA** | External (CIAM) | `<QA_TENANT_ID>` | `helios-iam-api-qa` | `<QA_APP_ID>` |
| **Prod** | External (CIAM) | `<PROD_TENANT_ID>` | `helios-iam-api-prod` | `<PROD_APP_ID>` |

### Extension Attribute Details

**Custom attribute name:** `customerId`  
**Full extension name format:** `extension_<appId_without_hyphens>_customerId`

**Example for Dev environment:**
- Application ID: `bca3e3f4-473a-49da-9631-6e7b3aba7b4a`
- App ID without hyphens: `bca3e3f4473a49da96316e7b3aba7b4a`
- Full extension name: `extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId`
- Emitted claim name in JWT: `extn.customerId`

---

## Implementation Steps

### Step 1: Get the Application ID (if not already known)

```bash
# Login to the External Tenant
az login --tenant <TENANT_ID> --allow-no-subscriptions

# List applications to find the IAM API app
az ad app list --filter "startswith(displayName,'helios-iam-api')" \
  --query "[].{displayName:displayName, appId:appId}" -o table
```

### Step 2: Calculate the Extension Attribute Name

```bash
# For Dev environment example:
APP_ID="bca3e3f4-473a-49da-9631-6e7b3aba7b4a"
APP_ID_NO_HYPHENS=$(echo $APP_ID | tr -d '-')
EXTENSION_NAME="extension_${APP_ID_NO_HYPHENS}_customerId"

echo "Full extension attribute name: $EXTENSION_NAME"
# Output: extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId
```

### Step 3: Download the Current Application Manifest

```bash
# Get the application object ID (different from application/client ID)
APP_OBJECT_ID=$(az ad app show --id $APP_ID --query id -o tsv)

# Download current manifest
az ad app show --id $APP_ID > app-manifest-backup.json
```

### Step 4: Update the Manifest with Optional Claims

Add or modify the `optionalClaims` section in the manifest JSON:

```json
{
  "optionalClaims": {
    "idToken": [
      {
        "name": "extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId",
        "source": null,
        "essential": false,
        "additionalProperties": []
      }
    ],
    "accessToken": [
      {
        "name": "extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId",
        "source": null,
        "essential": false,
        "additionalProperties": []
      }
    ],
    "saml2Token": []
  }
}
```

**IMPORTANT:** Use the **FULL** extension attribute name (with app ID and no hyphens) in the manifest. Azure will automatically emit it as `extn.customerId` in the token.

### Step 5: Apply the Manifest Update

```bash
# Create a patch file with just the optionalClaims section
cat > optional-claims-patch.json << 'EOF'
{
  "optionalClaims": {
    "idToken": [
      {
        "name": "extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId",
        "source": null,
        "essential": false,
        "additionalProperties": []
      }
    ],
    "accessToken": [
      {
        "name": "extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId",
        "source": null,
        "essential": false,
        "additionalProperties": []
      }
    ],
    "saml2Token": []
  }
}
EOF

# Update the application
az ad app update --id $APP_ID --optional-claims @optional-claims-patch.json
```

### Step 6: Grant API Permissions (if not already granted)

The application needs read permissions for user profiles:

```bash
# Add Microsoft Graph User.Read permission
az ad app permission add --id $APP_ID \
  --api 00000003-0000-0000-c000-000000000000 \
  --api-permissions e1fe6dd8-ba31-4d61-89e7-88639da4683d=Scope

# Grant admin consent
az ad app permission admin-consent --id $APP_ID
```

---

## Verification Steps

### 1. Verify Manifest Configuration

```bash
az ad app show --id $APP_ID --query optionalClaims
```

Expected output should show the extension attribute in both `idToken` and `accessToken`.

### 2. Test with a User Token

Create a test user with the `customerId` attribute populated and obtain a token:

```bash
# Get an access token for a test user
# (This requires user credentials or service principal with appropriate permissions)
az account get-access-token \
  --tenant $TENANT_ID \
  --resource api://$APP_ID \
  --query accessToken -o tsv | python3 -c "
import sys
import base64
import json
token = sys.stdin.read().strip()
payload = token.split('.')[1]
payload += '=' * (4 - len(payload) % 4)
decoded = base64.b64decode(payload)
print(json.dumps(json.loads(decoded), indent=2))
"
```

The decoded token should contain:
```json
{
  "extn.customerId": "c50e00b9-41aa-4c56-8f61-9b0061617fe3",
  ...
}
```

---

## Rollback Plan

If issues occur:

```bash
# Restore from backup
az ad app update --id $APP_ID --set optionalClaims=@app-manifest-backup.json
```

Or remove optional claims entirely:

```bash
az ad app update --id $APP_ID --remove optionalClaims
```

---

## Dependencies

- Azure CLI installed and configured
- Appropriate permissions to modify application registrations in the External Tenant
- Users must have the `customerId` extension attribute populated

---

## Definition of Done

- [ ] Optional claims configured in Dev environment
- [ ] Optional claims configured in QA environment
- [ ] Optional claims configured in Prod environment
- [ ] Token verification completed in each environment
- [ ] Configuration documented in infrastructure-as-code repository
- [ ] Runbook updated with configuration steps

---

## References

- **Azure AD Optional Claims Documentation:** https://learn.microsoft.com/en-us/azure/active-directory/develop/optional-claims
- **Extension Attributes in CIAM:** https://learn.microsoft.com/en-us/azure/active-directory-b2c/user-profile-attributes
- **Related PR:** (Link to IAM service code changes that consume this claim)

---

## Notes

- The extension attribute must be created BEFORE configuring optional claims
- CIAM requires the full extension name in config but emits the short form (`extn.*`) in tokens
- This is specific to Azure AD External Tenant (CIAM) - Workforce tenant may have different behavior
- Test thoroughly in Dev before promoting to QA/Prod


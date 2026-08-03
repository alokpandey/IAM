# Configure Service Principal App Roles for Group Management

## Overview
This guide explains how to configure App Roles for the Service Principal (`bca3e3f4-473a-49da-9631-6e7b3aba7b4a`) to enable group management operations.

## Service Principal Details
- **Client ID (App ID)**: `bca3e3f4-473a-49da-9631-6e7b3aba7b4a`
- **Tenant**: heliosexternaldev (External ID tenant) - `f31dc09f-b3a3-4fe5-92bd-f91499994fc4`

## Required App Roles

The following app roles need to be added to enable full group management:

| Role Value | Display Name | Description | Member Type |
|------------|--------------|-------------|-------------|
| `group.admin` | Group Admin | Full administrative access to group management | Applications |
| `group.write` | Group Write | Write access to group operations | Applications |
| `group.read` | Group Read | Read access to group information | Applications |

## Method 1: Azure Portal (Recommended)

### Step 1: Navigate to App Registration
1. Go to [Azure Portal](https://portal.azure.com)
2. Switch to the **heliosexternaldev** tenant
3. Navigate to: **Azure Active Directory** → **App registrations**
4. Click **"All applications"**
5. Search for App ID: `bca3e3f4-473a-49da-9631-6e7b3aba7b4a`

### Step 2: Add App Roles
1. In the app registration, click **"App roles"** in the left menu
2. Click **"Create app role"**
3. For each role, enter:

#### Role 1: group.admin
```
Display name: Group Admin
Allowed member types: ☑ Applications
Value: group.admin
Description: Allows full administrative access to group management operations including create, read, update, delete groups and assign roles to groups
Do you want to enable this app role? ☑ Yes
```

#### Role 2: group.write
```
Display name: Group Write
Allowed member types: ☑ Applications
Value: group.write
Description: Allows write access to group management operations including create, update, and delete groups
Do you want to enable this app role? ☑ Yes
```

#### Role 3: group.read
```
Display name: Group Read
Allowed member types: ☑ Applications
Value: group.read
Description: Allows read-only access to group information
Do you want to enable this app role? ☑ Yes
```

4. Click **"Apply"** for each role

### Step 3: Verify Configuration
1. Go to **"Manifest"** in the left menu
2. Find the `appRoles` section
3. Verify all three roles are present with `"isEnabled": true`

## Method 2: PowerShell Script

Save and run this PowerShell script (requires Azure AD PowerShell module):

```powershell
# Install module if needed
# Install-Module AzureAD

Connect-AzureAD -TenantId "f31dc09f-b3a3-4fe5-92bd-f91499994fc4"

$appId = "bca3e3f4-473a-49da-9631-6e7b3aba7b4a"
$app = Get-AzureADApplication -Filter "appId eq '$appId'"

# Define app roles
$appRoles = @(
    @{
        AllowedMemberTypes = @("Application")
        Description = "Allows full administrative access to group management operations"
        DisplayName = "Group Admin"
        Id = [Guid]::NewGuid()
        IsEnabled = $true
        Value = "group.admin"
    },
    @{
        AllowedMemberTypes = @("Application")
        Description = "Allows write access to group management operations"
        DisplayName = "Group Write"
        Id = [Guid]::NewGuid()
        IsEnabled = $true
        Value = "group.write"
    },
    @{
        AllowedMemberTypes = @("Application")
        Description = "Allows read-only access to group information"
        DisplayName = "Group Read"
        Id = [Guid]::NewGuid()
        IsEnabled = $true
        Value = "group.read"
    }
)

# Add to existing app roles or replace
$app.AppRoles = $appRoles
Set-AzureADApplication -ObjectId $app.ObjectId -AppRoles $appRoles

Write-Host "✅ App roles configured successfully!"
```

## Method 3: Azure CLI

```bash
# Login to the correct tenant
az login --tenant f31dc09f-b3a3-4fe5-92bd-f91499994fc4

# Get app object ID
APP_OBJECT_ID=$(az ad app show --id bca3e3f4-473a-49da-9631-6e7b3aba7b4a --query id -o tsv)

# Create roles JSON (replace UUIDs with actual GUIDs)
cat > app-roles.json << 'EOF'
{
  "appRoles": [
    {
      "allowedMemberTypes": ["Application"],
      "description": "Allows full administrative access to group management operations",
      "displayName": "Group Admin",
      "id": "GENERATE_GUID_1",
      "isEnabled": true,
      "value": "group.admin"
    },
    {
      "allowedMemberTypes": ["Application"],
      "description": "Allows write access to group management operations",
      "displayName": "Group Write",
      "id": "GENERATE_GUID_2",
      "isEnabled": true,
      "value": "group.write"
    },
    {
      "allowedMemberTypes": ["Application"],
      "description": "Allows read-only access to group information",
      "displayName": "Group Read",
      "id": "GENERATE_GUID_3",
      "isEnabled": true,
      "value": "group.read"
    }
  ]
}
EOF

# Update app
az rest --method PATCH \
  --uri "https://graph.microsoft.com/v1.0/applications/$APP_OBJECT_ID" \
  --headers "Content-Type=application/json" \
  --body @app-roles.json
```

## Verification

After configuration, get a new token and verify it contains the roles:

```bash
curl -X POST "https://login.microsoftonline.com/f31dc09f-b3a3-4fe5-92bd-f91499994fc4/oauth2/v2.0/token" \
  -d "client_id=bca3e3f4-473a-49da-9631-6e7b3aba7b4a" \
  -d "client_secret=${SECRET_REDACTED}" \
  -d "scope=api://bca3e3f4-473a-49da-9631-6e7b3aba7b4a/.default" \
  -d "grant_type=client_credentials" | jq -r '.access_token' | cut -d'.' -f2 | base64 -d | jq '.roles'
```

Expected output:
```json
[
  "group.admin",
  "group.write", 
  "group.read"
]
```

## Notes
- App roles are **automatically** granted to the Service Principal when `allowedMemberTypes` is set to "Application"
- No additional assignment step is needed
- Changes take effect immediately - just request a new token
- The `roles` claim in the JWT will contain these role values


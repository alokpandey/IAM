# IAM System Bootstrap - Lessons Learned and Corrected Steps

## 🎯 Purpose

This document captures the **actual steps required** to bootstrap the IAM system in a new environment (like QA), including the critical chicken-and-egg problems we encountered and how to resolve them. This is a companion to the main onboarding overview and reflects real-world implementation experience.

---

## 🚨 Critical Chicken-and-Egg Problems Discovered

### Problem 1: Service Principal Needs Permissions Before It Can Create Resources

**The Issue:**
- The IAM service needs to create organizations, hierarchies, and users
- But to do this, it needs **permissions** in the IAM database
- However, to **assign** permissions, we need the service principal to already be registered
- And to register it properly, we need to know its **correct Object ID**

**The Confusion:**
- Azure AD has TWO different Object IDs for a service principal:
  1. **Application Object ID** - The app registration ID
  2. **Enterprise Application Object ID** - The actual service principal ID
- The JWT token contains the **Enterprise Application OID** (from `oid` claim)
- The IAM database must use this **Enterprise Application OID**, not the app registration ID

### Problem 2: Graph API Permissions Require Admin Consent

**The Issue:**
- The IAM service needs Microsoft Graph API permissions to create users
- These permissions must be granted **with admin consent** in Azure AD
- Without admin consent, the service cannot create users even if it has the client secret

### Problem 3: Extension Attributes Must Be Configured Before User Creation

**The Issue:**
- Users need the `customerId` extension attribute set during creation
- The extension attribute must be registered in the Azure AD app **before** users are created
- Optional claims must be configured to include the extension attribute in tokens

---

## ✅ Corrected Bootstrap Sequence

Based on our QA environment setup experience, here is the **correct order** of operations:

---

### **Step 1: Create and Configure Azure AD App Registrations (Terraform/Manual)**

**What to Do:**
1. Create the IAM service app registration in the **external CIAM tenant**
2. Configure **API permissions** with **admin consent granted**:
   - `User.ReadWrite.All` (Microsoft Graph)
   - `Directory.ReadWrite.All` (Microsoft Graph)
   - `Application.ReadWrite.All` (Microsoft Graph, only if IAM manages app registrations)
3. Generate a **client secret** and store it in Azure Key Vault
4. Configure **redirect URIs** for interactive flows (if needed)
5. Enable **implicit flow** if using token response type (for testing)
6. Register the **extension attribute** for `customerId`:
   ```bash
   az ad app extension create \
     --application-id <app-id> \
     --name customerId \
     --data-type String \
     --target-objects User
   ```
7. Configure **optional claims** to include the extension attribute in tokens
8. Set `api.acceptMappedClaims` to `null` to allow extension attributes

**Critical Details:**
- Use the **external/CIAM tenant** for user-facing applications
- Admin consent must be granted by a Global Administrator or Application Administrator
- The extension attribute full name will be `extension_{appIdWithoutHyphens}_customerId`

**Tools:**
- Terraform (preferred) via `helios-infra` repository
- Or Azure CLI / Azure Portal (manual)

**Outputs:**
- App (Client) ID
- Tenant ID
- Extension attribute full name
- Client secret (stored in Key Vault)

---

### **Step 2: Get the Correct Enterprise Application Object ID**

**What to Do:**
1. After the app registration is created, Azure automatically creates an Enterprise Application (service principal)
2. Find the **Enterprise Application Object ID**:
   ```bash
   # Login to the external tenant
   az login --tenant <external-tenant-id> --allow-no-subscriptions
   
   # Get the enterprise application (service principal) object ID
   az ad sp show --id <app-client-id> --query id -o tsv
   ```
3. **This is the OID that will appear in JWT tokens** (`oid` claim)
4. **This is the OID you must use in the IAM database**

**Critical Details:**
- The `oid` claim in JWT tokens = Enterprise Application Object ID
- The Application Object ID ≠ the OID in tokens
- If you use the wrong OID, the service principal won't be recognized by IAM

**Example:**
```bash
# DEV Example
App (Client) ID: bca3e3f4-473a-49da-9631-6e7b3aba7b4a
App Object ID: 12345678-1234-1234-1234-123456789012  # ← WRONG for database
Enterprise App OID: 87654321-4321-4321-4321-210987654321  # ← CORRECT for database
```

---

### **Step 3: Seed System Roles in IAM Database (SQL Script)**

**What to Do:**
1. Connect to the IAM database (Fabric SQL)
2. Run the role seeding script to create the **`iam-admin`** role
3. This role must have **ALL permissions** needed for bootstrapping

**SQL Script:**
```sql
-- Create iam-admin role with all permissions
DECLARE @IamAdminRoleId UNIQUEIDENTIFIER = NEWID();

INSERT INTO security.Roles
(RoleId, TenantId, RoleName, Description, ApplicableScopes, IsSystemRole,
 IsActive, IsDeleted, CreatedAtUTC, UpdatedAtUTC, CreatedBy, UpdatedBy)
VALUES
(@IamAdminRoleId, NULL, 'iam-admin', 'IAM administrator with full system access',
 '["SYSTEM", "ORGANIZATION", "REGION", "SITE", "DEVICE"]', 1,
 1, 0, GETUTCDATE(), GETUTCDATE(), 'system-bootstrap', 'system-bootstrap');

-- Create permissions for iam-admin (repeat for all needed permissions)
INSERT INTO security.RolePermissions
(RolePermissionId, RoleId, Permission, ResourceType,
 IsActive, IsDeleted, CreatedAtUTC, UpdatedAtUTC, CreatedBy, UpdatedBy)
VALUES
(NEWID(), @IamAdminRoleId, 'iam.organization.create', 'ORGANIZATION',
 1, 0, GETUTCDATE(), GETUTCDATE(), 'system-bootstrap', 'system-bootstrap'),
(NEWID(), @IamAdminRoleId, 'iam.user.create', 'ORGANIZATION',
 1, 0, GETUTCDATE(), GETUTCDATE(), 'system-bootstrap', 'system-bootstrap'),
(NEWID(), @IamAdminRoleId, 'iam.hierarchy.create', 'ORGANIZATION',
 1, 0, GETUTCDATE(), GETUTCDATE(), 'system-bootstrap', 'system-bootstrap');
-- Add all other permissions...
```

**Critical Details:**
- The `iam-admin` role must be created **before** assigning it to the service principal
- TenantId should be `NULL` for system-level roles
- Set `IsSystemRole = 1` for built-in roles

**Tools:**
- Direct SQL connection to Fabric SQL database
- Azure Data Studio, SQL Server Management Studio, or `sqlcmd`

---

### **Step 4: Register Service Principal in IAM Database**

**What to Do:**
1. Use the **Enterprise Application Object ID** from Step 2
2. Register the service principal in the IAM database
3. Assign the **`iam-admin`** role to the service principal

**SQL Script:**
```sql
-- Register the IAM service principal
DECLARE @ServicePrincipalId UNIQUEIDENTIFIER = NEWID();
DECLARE @EnterpriseAppOID UNIQUEIDENTIFIER = '<enterprise-app-oid-from-step-2>';

INSERT INTO security.ServicePrincipals
(ServicePrincipalId, IdentityProviderObjectId, DisplayName, ApplicationId,
 IsActive, IsDeleted, CreatedAtUTC, UpdatedAtUTC, CreatedBy, UpdatedBy)
VALUES
(@ServicePrincipalId, @EnterpriseAppOID, 'IAM Service Principal', '<app-client-id>',
 1, 0, GETUTCDATE(), GETUTCDATE(), 'system-bootstrap', 'system-bootstrap');

-- Assign iam-admin role to the service principal
DECLARE @IamAdminRoleId UNIQUEIDENTIFIER;
SELECT @IamAdminRoleId = RoleId FROM security.Roles WHERE RoleName = 'iam-admin';

INSERT INTO security.ServicePrincipalRoles
(ServicePrincipalRoleId, ServicePrincipalId, RoleId,
 IsActive, IsDeleted, CreatedAtUTC, UpdatedAtUTC, CreatedBy, UpdatedBy)
VALUES
(NEWID(), @ServicePrincipalId, @IamAdminRoleId,
 1, 0, GETUTCDATE(), GETUTCDATE(), 'system-bootstrap', 'system-bootstrap');
```

**Critical Details:**
- `IdentityProviderObjectId` MUST be the **Enterprise Application OID**, not the app registration ID
- You can verify this by decoding a token and checking the `oid` claim matches
- The service principal must be assigned the `iam-admin` role **at the system level**

**Verification:**
```sql
-- Verify the service principal is registered correctly
SELECT 
    sp.ServicePrincipalId,
    sp.IdentityProviderObjectId,
    sp.DisplayName,
    r.RoleName
FROM security.ServicePrincipals sp
JOIN security.ServicePrincipalRoles spr ON sp.ServicePrincipalId = spr.ServicePrincipalId
JOIN security.Roles r ON spr.RoleId = r.RoleId
WHERE sp.IdentityProviderObjectId = '<enterprise-app-oid>';
```

---

### **Step 5: Configure Key Vault and Kubernetes Secrets**

**What to Do:**
1. Create or identify the Key Vault for the environment
2. Add the IAM service client secret to the Key Vault:
   ```bash
   az keyvault secret set \
     --vault-name <key-vault-name> \
     --name azure-ad-client-secret \
     --value "<client-secret-from-step-1>"
   ```
3. Configure the **SecretProviderClass** in `helios-gitops` to reference the Key Vault
4. Ensure the AKS kubelet managed identity has `Key Vault Secrets User` role on the vault

**Critical Details:**
- The Key Vault name can be anything, but convention is `kv-helios-{env}-iam-{suffix}`
- The secret name must match what the SecretProviderClass expects (usually `azure-ad-client-secret`)
- The SecretProviderClass syncs secrets to the Kubernetes Secret `iam-service-secrets`
- The pod reads environment variables from this Kubernetes Secret

**Tools:**
- Azure CLI for adding secrets
- `helios-gitops` repository for SecretProviderClass configuration
- Terraform (in `helios-infra`) for RBAC assignments

---

### **Step 6: Deploy IAM Service and Verify Bootstrap**

**What to Do:**
1. Deploy the IAM service to AKS (via GitOps/ArgoCD from `helios-gitops`)
2. Verify the pod starts successfully and can read secrets
3. Check logs for any authentication errors
4. Test that the service can authenticate to Microsoft Graph API

**Verification:**
```bash
# Check pod status
kubectl get pods -n <namespace> | grep iam

# Check pod logs
kubectl logs -n <namespace> <iam-pod-name> | grep -i "graph"

# Verify environment variables are set
kubectl exec -n <namespace> <iam-pod-name> -- env | grep AZURE_AD_CLIENT_SECRET
```

**Expected Output:**
- Pod should be in `Running` state
- Logs should show "initializing azure ad credential for tenant: <tenant-id>"
- Logs should show "Graph service client initialized successfully"
- No "Invalid client secret" or "Forbidden" errors

---

### **Step 7: Create First Organization and Hierarchy**

**What to Do:**
1. Use the IAM API or `helios-admin-cli` to create the first organization
2. Create the resource hierarchy (Organization → Regions → Sites → Devices)
3. Create the first admin user for the organization

**Using IAM API:**
```bash
# Get a service principal token
TOKEN=$(curl -X POST "https://login.microsoftonline.com/<tenant-id>/oauth2/v2.0/token" \
  -d "client_id=<iam-app-id>" \
  -d "client_secret=<client-secret>" \
  -d "scope=api://<iam-app-id>/.default" \
  -d "grant_type=client_credentials" | jq -r '.access_token')

# Create organization
curl -X POST "https://<iam-api-url>/organizations" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "organizationKey": "PRIME-GROUP",
    "organizationName": "Prime Group",
    "tenantId": "b018c34a-a6ed-42f9-987c-0b8ba24ac253"
  }'

# Create hierarchy (example)
curl -X POST "https://<iam-api-url>/resources" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "resourceName": "North America Region",
    "resourceType": "REGION",
    "parentResourceId": "<org-resource-id>",
    "tenantId": "b018c34a-a6ed-42f9-987c-0b8ba24ac253"
  }'
```

**Critical Details:**
- The organization creation must be done by a principal with the `iam-admin` role
- The tenant ID must be a unique GUID for each organization
- The organization key must be unique across all organizations

---

### **Step 8: Create First Admin User with Roles**

**What to Do:**
1. Create the first admin user in Azure AD and IAM database
2. Set the `customerId` extension attribute on the user
3. Assign the user to the `OrgAdmin` group or directly assign admin roles

**Using IAM API:**
```bash
# Create user (this calls Microsoft Graph API internally)
curl -X POST "https://<iam-api-url>/users" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "email": "admin@<domain>",
    "displayName": "Admin User",
    "tenantId": "b018c34a-a6ed-42f9-987c-0b8ba24ac253"
  }'

# Assign role to user
curl -X POST "https://<iam-api-url>/role-assignments" \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "<user-id>",
    "roleId": "<admin-role-id>",
    "scopeId": "<org-resource-id>",
    "scopeType": "ORGANIZATION",
    "tenantId": "b018c34a-a6ed-42f9-987c-0b8ba24ac253"
  }'
```

**Critical Details:**
- The user creation endpoint automatically sets the `customerId` extension attribute
- The `IdentityProviderSyncStatus` must be set to `SYNCED` to enable extension attribute fetching
- The admin user should be assigned a role at the organization scope to manage all resources

---

### **Step 9: Verify Admin User Can Authenticate and Create Users**

**What to Do:**
1. Have the admin user login via the UI or get a token via OAuth flow
2. Verify the token contains the `extn.customerId` claim
3. Test that the admin user can create additional users via the `/users` API

**Verification:**
```bash
# Get user token (implicit flow or authorization code flow)
# Decode the token at https://jwt.ms

# Expected claims:
{
  "oid": "<user-object-id>",
  "email": "admin@<domain>",
  "extn.customerId": "b018c34a-a6ed-42f9-987c-0b8ba24ac253",
  "roles": ["Admin"] // if app roles are used
}

# Test creating a new user
curl -X POST "https://<iam-api-url>/users" \
  -H "Authorization: Bearer <user-token>" \
  -H "Content-Type: application/json" \
  -d '{
    "email": "operator@<domain>",
    "displayName": "Operator User"
  }'
```

**Expected Result:**
- Token should contain `extn.customerId` with the correct tenant ID
- Admin user should be able to create new users successfully
- Newly created users should automatically get the `customerId` extension attribute set

---

## 📋 Quick Reference Checklist

Use this checklist when bootstrapping a new environment:

- [ ] **Step 1:** Create Azure AD app registration with Graph API permissions (admin consent granted)
- [ ] **Step 1:** Register extension attribute for `customerId`
- [ ] **Step 1:** Configure optional claims to include extension attribute
- [ ] **Step 1:** Generate client secret and store in Key Vault
- [ ] **Step 2:** Get the **Enterprise Application Object ID** (not app registration ID)
- [ ] **Step 3:** Seed `iam-admin` role with all permissions in database
- [ ] **Step 4:** Register service principal in database using **Enterprise Application OID**
- [ ] **Step 4:** Assign `iam-admin` role to service principal
- [ ] **Step 5:** Configure Key Vault with client secret
- [ ] **Step 5:** Configure SecretProviderClass in `helios-gitops`
- [ ] **Step 5:** Grant AKS managed identity access to Key Vault
- [ ] **Step 6:** Deploy IAM service and verify it starts successfully
- [ ] **Step 6:** Verify Graph API authentication works
- [ ] **Step 7:** Create first organization via API
- [ ] **Step 7:** Create resource hierarchy
- [ ] **Step 8:** Create first admin user with extension attribute
- [ ] **Step 8:** Assign admin role to first user
- [ ] **Step 9:** Verify admin user can login and token has `extn.customerId`
- [ ] **Step 9:** Verify admin user can create additional users

---

## 🎯 Key Takeaways

1. **Order Matters:** You cannot create users before the service principal has permissions
2. **Use the Correct OID:** Always use the Enterprise Application Object ID, not the app registration ID
3. **Admin Consent Required:** Graph API permissions must have admin consent granted
4. **Extension Attributes First:** Configure extension attributes before creating users
5. **Service Principal Bootstrap:** The service principal must be registered and assigned roles before it can create resources
6. **Key Vault Name Doesn't Matter:** The application only sees environment variables, not Key Vault names

---

## 📞 Troubleshooting

### "Invalid client secret"
- Verify the secret in Key Vault matches the Azure AD app registration
- Check that SecretProviderClass is syncing secrets correctly
- Restart IAM pods to pick up new secrets

### "Forbidden" when calling Graph API
- Verify admin consent was granted for Graph API permissions
- Check that the app has `User.ReadWrite.All` permission
- Verify the client ID and tenant ID are correct

### User created but no extension attribute
- Check that optional claims are configured
- Verify `api.acceptMappedClaims` is set to `null`
- Ensure `IdentityProviderSyncStatus` is set to `SYNCED`

### Service principal not recognized
- Verify you used the **Enterprise Application OID**, not the app registration ID
- Decode a token and check the `oid` claim matches the database
- Re-register the service principal with the correct OID


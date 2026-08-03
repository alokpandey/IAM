# Bootstrap Admin Service Principal for QA

This guide shows how to bootstrap an admin service principal when you don't have one yet.

## 🚨 **The Problem**

You want to create roles using the CLI, but the CLI command requires `iam.role.create` permission, which is part of the `iam-admin` role that doesn't exist yet in QA.

**Classic Chicken-and-Egg Problem!**

---

## ✅ **Solution Options**

### **Option 1: Use Existing Admin SP from DEV**

If you already have an admin SP in DEV that's registered in QA, use its credentials:

```bash
cd /Users/alokpandey/helios-infra/helios-admin-cli

# Check what admin SPs you have
ls -la *admin*credentials.json

# View the credentials
cat iam-admin-sp-credentials.json
cat iam-admin-sp-2-credentials.json
```

**Output shows:**
- `iam-admin-sp`: Client ID `b77ae154-a631-49bb-a267-21a7fc7aa9d0`
- `iam-admin-sp-2`: Client ID `0da96d5a-009d-417b-8e3c-f56445ac5dc3`

**Then update your QA environment to use one of these:**

```bash
# Set QA environment
export AZURE_TENANT_ID="dcd356af-9301-4c90-9ff9-0efe9f0d6d07"
export IAM_API_CLIENT_ID="4286302e-5500-4337-9bb4-5c19d463bcb4"
export HELIOS_IAM_URL="https://helios-qa-apim.azure-api.net/iam/v1"

# Use existing admin SP (if it exists in QA tenant too)
export AZURE_CLIENT_ID="b77ae154-a631-49bb-a267-21a7fc7aa9d0"
export AZURE_CLIENT_SECRET="${SECRET_REDACTED}"

# Try creating the role
poetry run helios-admin-cli role create \
  --name "iam-admin" \
  --description "System administrator role with full access to IAM operations" \
  --permission "iam.role.create:iam" \
  --non-interactive
```

**Note:** This only works if the SP exists in the QA tenant. If it's DEV-only, this won't work.

---

### **Option 2: Use Azure AD Application Administrator**

Use an Azure AD admin account to create a temporary bootstrap SP:

#### **Step 1: Create Bootstrap SP via Azure Portal**

1. Go to Azure Portal → Azure Active Directory (QA Tenant)
2. Navigate to **App registrations** → **New registration**
3. Name: `qa-bootstrap-admin-sp`
4. Create a client secret
5. Note the Client ID and Secret

#### **Step 2: Manually Register in IAM Database**

You need database access to insert the SP record:

```sql
-- Connect to QA IAM database
USE HeliosIAM_QA;

-- Insert the bootstrap SP
DECLARE @SPId UNIQUEIDENTIFIER = NEWID();
DECLARE @ObjectId NVARCHAR(255) = '<object-id-from-azure>';
DECLARE @ClientId NVARCHAR(255) = '<client-id-from-azure>';

INSERT INTO security.ServicePrincipals 
(ServicePrincipalId, ObjectId, ClientId, DisplayName, PrincipalType, Scope, TenantId, IsActive, IsDeleted, CreatedAtUTC, CreatedBy, UpdatedAtUTC, UpdatedBy)
VALUES 
(@SPId, @ObjectId, @ClientId, 'qa-bootstrap-admin-sp', 'service', 'system', 'dcd356af-9301-4c90-9ff9-0efe9f0d6d07', 1, 0, GETUTCDATE(), 'manual-bootstrap', GETUTCDATE(), 'manual-bootstrap');

-- Get the iam-admin role ID (if it exists) or create it
DECLARE @RoleId UNIQUEIDENTIFIER;
SELECT @RoleId = RoleId FROM security.Roles WHERE RoleName = 'iam-admin';

-- If role doesn't exist, you're in a catch-22 - see Option 3

-- Assign iam-admin role to the SP
INSERT INTO security.ServicePrincipalRoles
(ServicePrincipalRoleId, ServicePrincipalId, RoleId, IsActive, IsDeleted, CreatedAtUTC, CreatedBy, UpdatedAtUTC, UpdatedBy)
VALUES
(NEWID(), @SPId, @RoleId, 1, 0, GETUTCDATE(), 'manual-bootstrap', GETUTCDATE(), 'manual-bootstrap');
```

---

### **Option 3: Bootstrap Directly in Database (Nuclear Option)**

If QA database is empty and you need to seed everything:

#### **Create the iam-admin Role Directly in Database:**

```sql
-- Connect to QA IAM database
USE HeliosIAM_QA;

-- 1. Create iam-admin role
DECLARE @RoleId UNIQUEIDENTIFIER = NEWID();

INSERT INTO security.Roles
(RoleId, RoleName, Description, IsSystemRole, IsActive, IsDeleted, CreatedAtUTC, CreatedBy, UpdatedAtUTC, UpdatedBy)
VALUES
(@RoleId, 'iam-admin', 'System administrator role with full access to IAM operations including role assignments, resources, and roles', 1, 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap');

-- 2. Create all 33 permissions for iam-admin
INSERT INTO security.RolePermissions (RolePermissionId, RoleId, PermissionAction, ResourceType, IsActive, IsDeleted, CreatedAtUTC, CreatedBy, UpdatedAtUTC, UpdatedBy)
VALUES
-- User Management (7)
(NEWID(), @RoleId, 'iam.user.create', 'USER', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.user.read', 'USER', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.user.update', 'USER', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.user.delete', 'USER', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.user.list', 'USER', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.user.activate', 'USER', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.user.deactivate', 'USER', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
-- Group Management (8)
(NEWID(), @RoleId, 'iam.group.create', 'GROUP', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.group.read', 'GROUP', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.group.update', 'GROUP', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.group.delete', 'GROUP', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.group.list', 'GROUP', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.group.member.add', 'GROUP', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.group.member.remove', 'GROUP', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.group.member.list', 'GROUP', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
-- Group Role Management (3)
(NEWID(), @RoleId, 'iam.group.role.assign', NULL, 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.group.role.list', NULL, 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.group.role.unassign', NULL, 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
-- Role Assignment Management (4)
(NEWID(), @RoleId, 'iam.role-assignment.create', 'iam', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.role-assignment.read', 'iam', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.role-assignment.update', 'iam', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.role-assignment.delete', 'iam', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
-- Role Management (4)
(NEWID(), @RoleId, 'iam.role.create', 'iam', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.role.read', 'iam', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.role.update', 'iam', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.role.delete', 'iam', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
-- Resource Management (4)
(NEWID(), @RoleId, 'iam.resource.create', 'iam', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.resource.read', 'iam', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.resource.update', 'iam', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.resource.delete', 'iam', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
-- Authorization (2)
(NEWID(), @RoleId, 'iam.auth.check-access', 'authorization', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap'),
(NEWID(), @RoleId, 'iam.authorization.check', 'iam', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap');

SELECT 'iam-admin role created with ID: ' + CAST(@RoleId AS NVARCHAR(50));
```

#### **Then create and assign SP:**

```sql
-- Create bootstrap SP
DECLARE @SPId UNIQUEIDENTIFIER = NEWID();
INSERT INTO security.ServicePrincipals 
(ServicePrincipalId, ObjectId, ClientId, DisplayName, PrincipalType, Scope, TenantId, IsActive, IsDeleted, CreatedAtUTC, CreatedBy, UpdatedAtUTC, UpdatedBy)
VALUES 
(@SPId, '<azure-object-id>', '<azure-client-id>', 'qa-bootstrap-admin-sp', 'service', 'system', 'dcd356af-9301-4c90-9ff9-0efe9f0d6d07', 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap');

-- Assign iam-admin role
INSERT INTO security.ServicePrincipalRoles
(ServicePrincipalRoleId, ServicePrincipalId, RoleId, IsActive, IsDeleted, CreatedAtUTC, CreatedBy, UpdatedAtUTC, UpdatedBy)
VALUES
(NEWID(), @SPId, @RoleId, 1, 0, GETUTCDATE(), 'bootstrap', GETUTCDATE(), 'bootstrap');
```

---

## 🎯 **Recommended Approach**

**Best Option:** Use Option 1 if the DEV admin SP exists in both tenants.

**If QA is fresh:** Use Option 3 (database bootstrap) to seed the initial `iam-admin` role and SP, then use the CLI for everything else.

---

## ✅ **After Bootstrap**

Once you have a working admin SP in QA, you can use it to create all other roles and SPs via the CLI!


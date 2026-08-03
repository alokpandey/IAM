# QA User Role Assignment Guide

## 🚧 Current Situation

We successfully created 4 users in the QA External Tenant (Azure AD):
- ✅ admin@Heliosexternalqa.onmicrosoft.com
- ✅ operator@Heliosexternalqa.onmicrosoft.com
- ✅ executive@Heliosexternalqa.onmicrosoft.com
- ✅ opsmanager@Heliosexternalqa.onmicrosoft.com

All users have the extension attribute `extn.customerId` set to the Prime Group tenant ID.

## ❌ Challenge: Cannot Use IAM API to Register Users

The IAM `/users` endpoint tries to CREATE users in Azure AD, not import existing ones:
```
POST /users → Creates user in Azure AD → Then saves to IAM database
```

Since our users already exist in Azure AD, this fails with:
```
Failed to create user in Azure AD: Invalid client secret
```

## ✅ Solution: Direct Database Registration

We need to register these users directly in the IAM database using SQL.

### Files Created

1. **`qa-register-users-and-assign-roles.sql`** - SQL script to:
   - Register all 4 users in the IAM database
   - Show available roles
   - Provide template for role assignments

---

## 📋 Step-by-Step Process

### Step 1: Get Database Access

You need access to the QA Microsoft Fabric SQL database. See `QA-DATABASE-CONNECTION-GUIDE.md` for details.

**Contact Fabric Admins:**
- Sudhir Mekala (sudhir.mekala@qcellsces.onmicrosoft.com)
- Sanjeev Lakkaraju (sanjeev.lakkaraju@qcellsces.onmicrosoft.com)  
- James Avery (james.avery@qcellsces.onmicrosoft.com)

### Step 2: Run the User Registration Script

```sql
-- Connect to QA Fabric SQL database
-- Database: HeliosIAM
-- Run: qa-register-users-and-assign-roles.sql
```

This will:
1. Register all 4 users in `security.Users` table
2. List all available roles in the system
3. Print user IDs for reference

### Step 3: Check What Roles Exist in QA

The script will output all available roles. Common roles might include:
- `organization-admin` - Full admin access at org level
- `organization-viewer` - Read-only at org level
- `site-admin` - Site-level admin
- `ups-admin` - Device-specific roles
- etc.

**Important:** The exact roles depend on what has been seeded in the QA environment.

### Step 4: Create Role Assignments

Once you know which roles exist, manually create the assignments based on your requirements.

**Example: Assign "organization-admin" to Admin User**

```sql
DECLARE @AdminUserId UNIQUEIDENTIFIER = '<user-id-from-step-2>';
DECLARE @RoleId UNIQUEIDENTIFIER = '<role-id-from-roles-list>';
DECLARE @OrgResourceId UNIQUEIDENTIFIER = '2edbbd85-6102-4e8c-bfeb-20b359da37ed';
DECLARE @TenantId UNIQUEIDENTIFIER = 'b018c34a-a6ed-42f9-987c-0b8ba24ac253';

INSERT INTO security.RoleAssignments
(RoleAssignmentId, TenantId, UserId, RoleId, ScopeId, ScopeType,
 IsActive, IsDeleted, CreatedAtUTC, UpdatedAtUTC, CreatedBy, UpdatedBy)
VALUES
(NEWID(), @TenantId, @AdminUserId, @RoleId, @OrgResourceId, 'ORGANIZATION',
 1, 0, GETUTCDATE(), GETUTCDATE(), 'qa-setup', 'qa-setup');
```

---

## 🎯 Typical Role Mapping

Based on your requirements:

| User | Suggested Role | Reasoning |
|------|----------------|-----------|
| **admin** | `organization-admin` | Full administrative access across the org |
| **operator** | `site-admin` or `operator` role | Operational tasks at site level |
| **executive** | `organization-viewer` or `executive` role | Read-only access for reporting |
| **opsmanager** | `region-admin` or `ops-manager` role | Management access at region level |

**⚠️ Note:** The exact role names depend on what exists in QA. You'll see the actual available roles when you run the SQL script.

---

## 📊 QA Environment Details

| Property | Value |
|----------|-------|
| **Tenant ID** | `b018c34a-a6ed-42f9-987c-0b8ba24ac253` (Prime Group) |
| **Organization Resource ID** | `2edbbd85-6102-4e8c-bfeb-20b359da37ed` (PRIME-GROUP) |
| **Database** | HeliosIAM (Microsoft Fabric SQL) |

### User Object IDs (Azure AD)

| User | Object ID |
|------|-----------|
| admin | `f40b9502-93c2-40bb-9390-5cb3fbda7772` |
| operator | `1315a69c-fe2f-4536-aa55-ec7541dbdd41` |
| executive | `0f9a7d20-8992-482b-aa14-b64f52401820` |
| opsmanager | `8aa370e9-0c1a-4abd-b796-fb3caea8ea91` |

---

## 🔄 Alternative: Create Roles if They Don't Exist

If the QA environment doesn't have the roles you need, you can create them:

```sql
-- Example: Create "Admin" role
DECLARE @AdminRoleId UNIQUEIDENTIFIER = NEWID();

INSERT INTO security.Roles
(RoleId, TenantId, RoleName, Description, ApplicableScopes, IsSystemRole,
 IsActive, IsDeleted, CreatedAtUTC, UpdatedAtUTC, CreatedBy, UpdatedBy)
VALUES
(@AdminRoleId, NULL, 'Admin', 'System administrator with full access',
 '["ORGANIZATION", "REGION", "SITE"]', 1,
 1, 0, GETUTCDATE(), GETUTCDATE(), 'qa-setup', 'qa-setup');

-- Then create role permissions
-- (See HierarchicalRbacSeeder.java for permission examples)
```

---

## ✅ Verification

After assigning roles, verify with:

```sql
-- Check user registrations
SELECT UserId, Email, DisplayName, IdentityProviderObjectId, TenantId
FROM security.Users
WHERE Email LIKE '%@Heliosexternalqa.onmicrosoft.com';

-- Check role assignments
SELECT 
    u.Email,
    r.RoleName,
    ra.ScopeType,
    res.ResourceName as ScopeName
FROM security.RoleAssignments ra
JOIN security.Users u ON ra.UserId = u.UserId
JOIN security.Roles r ON ra.RoleId = r.RoleId
LEFT JOIN security.ResourceHierarchy res ON ra.ScopeId = res.ResourceId
WHERE u.Email LIKE '%@Heliosexternalqa.onmicrosoft.com';
```

---

## 📞 Need Help?

1. **Database Access Issues** → Contact Fabric admins (listed above)
2. **Role Questions** → Check `src/main/java/com/iam/util/HierarchicalRbacSeeder.java` for role definitions
3. **Permission Issues** → See `CONTRIBUTING.md` for IAM permission model

---

## 📁 Related Files

- `qa-register-users-and-assign-roles.sql` - Main registration script
- `QA-USERS-SUMMARY.md` - Azure AD user details
- `QA-EXTENSION-ATTRIBUTE-SETUP-SUMMARY.md` - Extension attribute setup
- `QA-DATABASE-CONNECTION-GUIDE.md` - How to connect to Fabric SQL
- `create-qa-users-with-extension.sh` - Script that created the Azure AD users


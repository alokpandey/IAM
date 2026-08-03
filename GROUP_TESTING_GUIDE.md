# Group Feature Testing Guide

## Overview
This guide provides step-by-step instructions for testing the Group CRUD operations and Group Member management features on your local server.

## Prerequisites

1. **Server Running**: The IAM service should be running on `localhost:8080` with context path `/api`
   - ✅ Server is running (see terminal output above)

2. **Access Token**: You need a valid JWT access token for authentication
   - Get token from Azure AD (CIAM tenant)
   - Or use an existing user token

3. **Tenant ID**: Your tenant UUID (extracted from token or provided)

4. **User ID**: At least one user ID for testing group membership

## Server Status

✅ Server started successfully on port 8080
✅ Context path: `/api`
✅ Profile: `local`
✅ Database: Connected to Microsoft Fabric SQL

## Available Endpoints

### Group CRUD Operations

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/groups` | Get all groups for tenant |
| GET | `/api/groups/{groupId}` | Get specific group by ID |
| POST | `/api/groups` | Create new group |
| PUT | `/api/groups/{groupId}` | Update existing group |
| DELETE | `/api/groups/{groupId}` | Delete group (soft delete) |

### Group Member Operations

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/groups/{groupId}/members` | Get all members of a group |
| POST | `/api/groups/{groupId}/members` | Add user to group |
| DELETE | `/api/groups/{groupId}/members/{userId}` | Remove user from group |

## Required Permissions

- **Create Group**: `iam.group.create` permission OR `group.write`/`group.admin` role
- **Read Group**: `iam.group.list` / `iam.group.read` permission OR `group.read` role
- **Update Group**: `iam.group.update` permission OR `group.write` role
- **Delete Group**: `iam.group.delete` permission OR `group.admin` role
- **Add Member**: `iam.group.member.add` permission OR `group.write` role
- **Remove Member**: `iam.group.member.remove` permission OR `group.write` role

## Testing Methods

### Method 1: Using Test Scripts (Recommended)

Two bash scripts have been created for your convenience:

#### 1. Test Group CRUD Operations
```bash
export ACCESS_TOKEN="your-jwt-token"
export TENANT_ID="your-tenant-id"

./scripts/test-groups.sh
```

This will test:
- ✅ Create a new group
- ✅ List all groups
- ✅ Get group by ID
- ✅ Update group

#### 2. Test Group Member Operations
```bash
export ACCESS_TOKEN="your-jwt-token"
export TENANT_ID="your-tenant-id"
export GROUP_ID="group-id-from-previous-test"
export USER_ID="valid-user-id"

./scripts/test-group-members.sh
```

This will test:
- ✅ List group members (empty)
- ✅ Add member to group
- ✅ List group members (with member)
- ✅ Remove member from group
- ✅ Verify member removed

### Method 2: Using cURL Directly

#### 1. Create a Group
```bash
curl -X POST "http://localhost:8080/api/groups?tenantId=YOUR_TENANT_ID" \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "groupName": "Engineering Team",
    "description": "Main engineering team"
  }'
```

#### 2. Get All Groups
```bash
curl -X GET "http://localhost:8080/api/groups?tenantId=YOUR_TENANT_ID" \
  -H "Authorization: Bearer YOUR_TOKEN"
```

#### 3. Get Group by ID
```bash
curl -X GET "http://localhost:8080/api/groups/GROUP_ID?tenantId=YOUR_TENANT_ID" \
  -H "Authorization: Bearer YOUR_TOKEN"
```

#### 4. Update Group
```bash
curl -X PUT "http://localhost:8080/api/groups/GROUP_ID?tenantId=YOUR_TENANT_ID" \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "description": "Updated description",
    "isActive": true
  }'
```

#### 5. Add Member to Group
```bash
curl -X POST "http://localhost:8080/api/groups/GROUP_ID/members?tenantId=YOUR_TENANT_ID" \
  -H "Authorization: Bearer YOUR_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "USER_ID"
  }'
```

#### 6. Get Group Members
```bash
curl -X GET "http://localhost:8080/api/groups/GROUP_ID/members?tenantId=YOUR_TENANT_ID" \
  -H "Authorization: Bearer YOUR_TOKEN"
```

#### 7. Remove Member from Group
```bash
curl -X DELETE "http://localhost:8080/api/groups/GROUP_ID/members/USER_ID?tenantId=YOUR_TENANT_ID" \
  -H "Authorization: Bearer YOUR_TOKEN"
```

#### 8. Delete Group
```bash
curl -X DELETE "http://localhost:8080/api/groups/GROUP_ID?tenantId=YOUR_TENANT_ID" \
  -H "Authorization: Bearer YOUR_TOKEN"
```

## Next Steps

After testing Group CRUD and Member operations, you can proceed to:

1. **Test Group Role Assignments** - Assign roles to groups instead of individual users
2. **Test Permission Inheritance** - Verify users inherit permissions from their group memberships
3. **Test Authorization with Groups** - Verify that authorization checks work correctly with group-based roles

## Notes

- All group operations are **tenant-isolated** - groups are scoped to a specific tenant
- Group names must be **unique within a tenant**
- Groups are stored **only in IAM database**, not in Azure AD (Entra)
- Delete operations are **soft deletes** (sets `isDeleted=true`, not physical deletion)
- Member operations automatically check that users belong to the same tenant as the group


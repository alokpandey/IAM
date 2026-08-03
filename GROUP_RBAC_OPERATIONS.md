# Group-Based RBAC Operations Guide

## Environment Setup

**Base URL:** `http://localhost:8080/api`
**Tenant ID:** `c50e00b9-41aa-4c56-8f61-9b0061617fe3`

### Get Access Token

```bash
TOKEN=$(curl -s -X POST "https://login.microsoftonline.com/f31dc09f-b3a3-4fe5-92bd-f91499994fc4/oauth2/v2.0/token" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "client_id=bca3e3f4-473a-49da-9631-6e7b3aba7b4a&client_secret=${SECRET_REDACTED}&scope=api://bca3e3f4-473a-49da-9631-6e7b3aba7b4a/.default&grant_type=client_credentials" \
  | jq -r '.access_token')
```

## Group Management Operations

### List All Groups

```bash
curl -X GET "http://localhost:8080/api/groups?tenantId=c50e00b9-41aa-4c56-8f61-9b0061617fe3" \
  -H "Authorization: Bearer YOUR_TOKEN_HERE" \
  -H "Content-Type: application/json"
```

### Get Specific Group by ID

```bash
curl -X GET "http://localhost:8080/api/groups/{groupId}?tenantId=c50e00b9-41aa-4c56-8f61-9b0061617fe3" \
  -H "Authorization: Bearer YOUR_TOKEN_HERE" \
  -H "Content-Type: application/json"
```

### Create a New Group

```bash
curl -X POST "http://localhost:8080/api/groups?tenantId=c50e00b9-41aa-4c56-8f61-9b0061617fe3" \
  -H "Authorization: Bearer YOUR_TOKEN_HERE" \
  -H "Content-Type: application/json" \
  -d '{
    "groupName": "Engineering Team",
    "description": "Software engineering team"
  }'
```

### Update Existing Group

```bash
curl -X PUT "http://localhost:8080/api/groups/{groupId}?tenantId=c50e00b9-41aa-4c56-8f61-9b0061617fe3" \
  -H "Authorization: Bearer YOUR_TOKEN_HERE" \
  -H "Content-Type: application/json" \
  -d '{
    "groupName": "Updated Engineering Team",
    "description": "Updated description"
  }'
```

### Delete Group (Soft Delete)

```bash
curl -X DELETE "http://localhost:8080/api/groups/{groupId}?tenantId=c50e00b9-41aa-4c56-8f61-9b0061617fe3" \
  -H "Authorization: Bearer YOUR_TOKEN_HERE" \
  -H "Content-Type: application/json"
```

## Group Membership Operations

### List All Members of a Group

```bash
curl -X GET "http://localhost:8080/api/groups/{groupId}/members?tenantId=c50e00b9-41aa-4c56-8f61-9b0061617fe3" \
  -H "Authorization: Bearer YOUR_TOKEN_HERE" \
  -H "Content-Type: application/json"
```

### Add User to Group

```bash
curl -X POST "http://localhost:8080/api/groups/{groupId}/members?tenantId=c50e00b9-41aa-4c56-8f61-9b0061617fe3" \
  -H "Authorization: Bearer YOUR_TOKEN_HERE" \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "a49d6f2d-a461-4ab6-b55c-e5ce703e165a"
  }'
```

### Remove User from Group (Soft Delete)

```bash
curl -X DELETE "http://localhost:8080/api/groups/{groupId}/members/{userId}?tenantId=c50e00b9-41aa-4c56-8f61-9b0061617fe3" \
  -H "Authorization: Bearer YOUR_TOKEN_HERE" \
  -H "Content-Type: application/json"
```

## Group Role Assignment Operations

### List All Role Assignments for a Group

```bash
curl -X GET "http://localhost:8080/api/groups/{groupId}/roles" \
  -H "Authorization: Bearer YOUR_TOKEN_HERE" \
  -H "Content-Type: application/json"
```

### Assign Role to Group at Specific Resource

```bash
curl -X POST "http://localhost:8080/api/groups/{groupId}/roles" \
  -H "Authorization: Bearer YOUR_TOKEN_HERE" \
  -H "Content-Type: application/json" \
  -d '{
    "roleId": "f7c59f99-37e6-42f3-8a3d-b2c5e4d87bda",
    "resourceId": "4c93629b-2323-46c2-abd1-53942129ed10"
  }'
```

### Revoke Role from Group (Soft Delete)

```bash
curl -X DELETE "http://localhost:8080/api/groups/{groupId}/roles/{roleId}/resources/{resourceId}" \
  -H "Authorization: Bearer YOUR_TOKEN_HERE" \
  -H "Content-Type: application/json"
```

## Access Check Operations

### Check User Access with Action and Resource

```bash
curl -X POST "http://localhost:8080/api/access/check?tenantId=c50e00b9-41aa-4c56-8f61-9b0061617fe3" \
  -H "Authorization: Bearer YOUR_TOKEN_HERE" \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "a49d6f2d-a461-4ab6-b55c-e5ce703e165a",
    "action": "helios.device.read",
    "resourceId": "4c93629b-2323-46c2-abd1-53942129ed10"
  }'
```

### Response Format

```json
{
  "allowed": true,
  "reason": "User has required permission through group assignment"
}
```

## How Access Check Works

The access check evaluates permissions from both individual role assignments and group-based role assignments.

### Evaluation Flow

1. System retrieves all direct role assignments for the user
2. System retrieves all groups the user is a member of
3. System retrieves all role assignments for those groups
4. For each role assignment (both direct and group-based), system checks:
   - Does the role have the required permission for the action?
   - Is the assignment at the requested resource or any ancestor resource?
5. If any assignment grants access, the check returns `allowed: true`
6. If no assignment grants access, the check returns `allowed: false`

### Resource Hierarchy Traversal

- Permissions assigned at **Organization** level apply to all Countries, Regions, Sites, and Devices under that Organization
- Permissions assigned at **Country** level apply to all Regions, Sites, and Devices under that Country
- Permissions assigned at **Region** level apply to all Sites and Devices under that Region
- Permissions assigned at **Site** level apply to all Devices under that Site
- Permissions assigned at **Device** level apply only to that specific Device

### Group-Based Access Inheritance

- When a user is added to a group, they inherit all role assignments from that group
- When a role is assigned to a group, all members of that group receive that permission
- When a user is removed from a group, they lose access granted through that group
- When a role is revoked from a group, all members lose that permission unless they have it through another assignment


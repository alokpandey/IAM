# Role Assignments API - Complete Guide

## API Endpoint

**Get Role Assignments for a User**

```
GET /role-assignments/user/{userId}?tenantId={tenantId}
```

## Parameters

| Parameter | Type | Location | Required | Description |
|-----------|------|----------|----------|-------------|
| `userId` | UUID | Path | Yes | The user's ID (Azure AD Object ID) |
| `tenantId` | UUID | Query | Optional* | The tenant/customer ID |

*Note: `tenantId` is optional for user tokens (extracted from `extn.customerId` claim) but **required for service principal tokens**.

## Authentication

Requires a valid Bearer token with:
- **Permission:** `iam.role-assignment.read` (for service principals or admins)
- **Self-access:** Users can view their own assignments without special permissions (`allowSelf=true`)

## Response Structure

Returns an array of `RoleAssignmentDTO` objects:

```json
[
  {
    "scopeAssignmentId": "uuid",
    "tenantId": "uuid",
    "userId": "uuid",
    "roleId": "uuid",
    "roleName": "Admin",
    "resourceId": "uuid",
    "resourceName": "PRIME-GROUP",
    "scopeType": "ORGANIZATION",
    "isActive": true,
    "createdAtUTC": "2024-01-15T10:30:00",
    "createdBy": "admin@example.com"
  }
]
```

## Field Descriptions

| Field | Type | Description |
|-------|------|-------------|
| `scopeAssignmentId` | UUID | Unique identifier for this role assignment |
| `tenantId` | UUID | The customer/tenant ID |
| `userId` | UUID | The user's Azure AD Object ID |
| `roleId` | UUID | The role's unique identifier |
| `roleName` | String | Human-readable role name (e.g., "Admin", "Operator") |
| `resourceId` | UUID | The resource where the role is assigned |
| `resourceName` | String | Human-readable resource name (e.g., "PRIME-GROUP") |
| `scopeType` | String | Resource type (e.g., "ORGANIZATION", "SITE", "DEVICE") |
| `isActive` | Boolean | Whether the assignment is currently active |
| `createdAtUTC` | DateTime | When the assignment was created |
| `createdBy` | String | Who created the assignment |

## QA Environment Configuration

### Tenant Information
- **QA Tenant ID:** `dcd356af-9301-4c90-9ff9-0efe9f0d6d07`
- **IAM App ID:** `4286302e-5500-4337-9bb4-5c19d463bcb4`
- **Prime Group Tenant ID:** `b018c34a-a6ed-42f9-987c-0b8ba24ac253`
- **Prime Group Resource ID:** `2edbbd85-6102-4e8c-bfeb-20b359da37ed`

### API Base URL
```
https://helios-qa-apim.azure-api.net/iam/v1
```

### QA Test Users

| User | Email | User ID | Role |
|------|-------|---------|------|
| Admin | admin@Heliosexternalqa.onmicrosoft.com | f40b9502-93c2-40bb-9390-5cb3fbda7772 | Admin |
| Operator | operator@Heliosexternalqa.onmicrosoft.com | 1315a69c-fe2f-4536-aa55-ec7541dbdd41 | Operator |
| Executive | executive@Heliosexternalqa.onmicrosoft.com | 0f9a7d20-8992-482b-aa14-b64f52401820 | Executive |
| OpsManager | opsmanager@Heliosexternalqa.onmicrosoft.com | 8aa370e9-0c1a-4abd-b796-fb3caea8ea91 | OpsManager |

## Usage Examples

### Step 1: Generate Service Principal Token

```bash
curl -X POST \
  "https://login.microsoftonline.com/dcd356af-9301-4c90-9ff9-0efe9f0d6d07/oauth2/v2.0/token" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "client_id=4286302e-5500-4337-9bb4-5c19d463bcb4" \
  -d "client_secret=YOUR_CLIENT_SECRET" \
  -d "scope=api://4286302e-5500-4337-9bb4-5c19d463bcb4/.default" \
  -d "grant_type=client_credentials"
```

**Response:**
```json
{
  "token_type": "Bearer",
  "expires_in": 3599,
  "access_token": "eyJ0eXAiOiJKV1QiLCJhbGc..."
}
```

### Step 2: Get Role Assignments

```bash
# Extract token
ACCESS_TOKEN=$(curl -s -X POST ... | jq -r '.access_token')

# Get role assignments for Admin user
curl -X GET \
  "https://helios-qa-apim.azure-api.net/iam/v1/role-assignments/user/f40b9502-93c2-40bb-9390-5cb3fbda7772?tenantId=b018c34a-a6ed-42f9-987c-0b8ba24ac253" \
  -H "Authorization: Bearer ${ACCESS_TOKEN}" \
  -H "Content-Type: application/json"
```

### Step 3: All Users (One-liner)

```bash
# Admin
curl -X GET "https://helios-qa-apim.azure-api.net/iam/v1/role-assignments/user/f40b9502-93c2-40bb-9390-5cb3fbda7772?tenantId=b018c34a-a6ed-42f9-987c-0b8ba24ac253" -H "Authorization: Bearer $ACCESS_TOKEN"

# Operator
curl -X GET "https://helios-qa-apim.azure-api.net/iam/v1/role-assignments/user/1315a69c-fe2f-4536-aa55-ec7541dbdd41?tenantId=b018c34a-a6ed-42f9-987c-0b8ba24ac253" -H "Authorization: Bearer $ACCESS_TOKEN"

# Executive
curl -X GET "https://helios-qa-apim.azure-api.net/iam/v1/role-assignments/user/0f9a7d20-8992-482b-aa14-b64f52401820?tenantId=b018c34a-a6ed-42f9-987c-0b8ba24ac253" -H "Authorization: Bearer $ACCESS_TOKEN"

# OpsManager
curl -X GET "https://helios-qa-apim.azure-api.net/iam/v1/role-assignments/user/8aa370e9-0c1a-4abd-b796-fb3caea8ea91?tenantId=b018c34a-a6ed-42f9-987c-0b8ba24ac253" -H "Authorization: Bearer $ACCESS_TOKEN"
```

## Automated Testing

Two scripts are provided for testing:

### 1. test-role-assignments-qa.sh
Actual test script that generates tokens and calls the API.

**Usage:**
```bash
export CLIENT_SECRET='your-qa-iam-client-secret'
./test-role-assignments-qa.sh
```

### 2. test-role-assignments-demo.sh
Demo script showing all commands and expected responses.

**Usage:**
```bash
./test-role-assignments-demo.sh
```

## Related Endpoints

- `GET /role-assignments/resource/{resourceId}` - Get assignments for a resource
- `GET /role-assignments/{assignmentId}` - Get specific assignment by ID
- `POST /role-assignments` - Assign a role to a user
- `PUT /role-assignments/{assignmentId}` - Update an assignment
- `DELETE /role-assignments/{assignmentId}` - Revoke an assignment

## Error Responses

| Status | Description |
|--------|-------------|
| 200 | Success - Returns array of assignments |
| 401 | Unauthorized - Invalid or missing token |
| 403 | Forbidden - Insufficient permissions |
| 404 | Not Found - User not found or no assignments |
| 500 | Internal Server Error |


# IAM Admin UI

A simple, clean React-based admin console for testing IAM service features.

## Features

- **Configuration**: Get Azure AD access tokens for API authentication
- **Group Management**: Create, list, and delete user groups
- **Group Members**: Add and remove users from groups
- **Group Roles**: Assign and unassign roles to groups at specific resource scopes
- **User Roles**: Manage direct role assignments to users
- **Check Access**: Test authorization decisions for user/resource/action combinations

## Prerequisites

1. IAM service running at `http://localhost:8080`
2. Node.js 18+ and npm installed

## Setup

```bash
cd ~/alokpandey/iam-admin-ui
npm install
```

## Running

```bash
npm start
```

The UI will open at `http://localhost:3000`

## Usage

### 1. Configuration Tab (First!)
- Enter your Azure Tenant ID, Client ID, and Client Secret
- Click "Get Access Token" to authenticate
- The token is valid for 1 hour

### 2. Groups Tab
- Create new groups with name and description
- View all existing groups
- Delete groups (soft delete)

### 3. Group Members Tab
- Enter a Group ID
- Add users to the group by User ID
- Remove users from the group
- View all current members

### 4. Group Roles Tab
- Enter a Group ID
- Assign roles to the group at a specific resource scope
- View all role assignments for the group
- Unassign roles from the group

### 5. User Roles Tab
- Enter a User ID
- Assign roles directly to the user at a specific resource scope
- View all direct role assignments for the user
- Revoke role assignments

### 6. Check Access Tab
- Enter User ID, Resource ID, and Action
- Test whether the user has permission to perform the action
- See the authorization decision (ALLOWED or DENIED) and reason

## Test Values

The UI includes these default test values (from PRIME-GROUP tenant):

- **User ID (Alok)**: `a49d6f2d-a461-4ab6-b55c-e5ce703e165a`
- **Executives Group**: `aae3711c-d83e-4422-a62d-a3d430d379a9`
- **Executive Role**: `f7c59f99-37e6-42f3-8a3d-b2c5e4d87bda`
- **PRIME-GROUP Org**: `4c93629b-2323-46c2-abd1-53942129ed10`
- **Sample Action**: `helios.device.read`

## Design

- Clean, minimal black text on white background
- No icons, emojis, or decorative elements
- Monospace font for technical clarity
- Simple table-based layouts
- Clear error and success messages

## Architecture

- **React 18** with TypeScript
- **Functional components** with hooks
- **Service layer** (`iamService.ts`) for all API calls
- **No external UI libraries** - pure HTML/CSS
- All API calls go to `http://localhost:8080/api`

## Development

```bash
npm start          # Start dev server
npm run build      # Build for production
npm test           # Run tests
```

## Notes

- All operations require a valid access token from the Configuration tab
- The UI calls the IAM service REST API directly
- CORS must be enabled on the IAM service for local development
- Tenant ID is required for all operations to enforce tenant isolation


# QA Environment IAM Admin Role Setup Commands

This document contains the commands to create the `iam-admin` role in the QA environment with all 33 permissions.

## Prerequisites

1. Navigate to `helios-infra/helios-admin-cli` directory
2. Set QA admin service principal credentials as environment variables

## Environment Setup

```bash
# QA Environment Configuration
export AZURE_TENANT_ID="dcd356af-9301-4c90-9ff9-0efe9f0d6d07"
export IAM_API_CLIENT_ID="4286302e-5500-4337-9bb4-5c19d463bcb4"
export HELIOS_IAM_URL="https://helios-qa-apim.azure-api.net/iam/v1"

# Set your QA admin SP credentials
export AZURE_CLIENT_ID="<your-qa-admin-sp-client-id>"
export AZURE_CLIENT_SECRET="<your-qa-admin-sp-client-secret>"
```

## Option 1: Single Command (All Permissions)

```bash
cd /Users/alokpandey/helios-infra/helios-admin-cli

poetry run helios-admin-cli role create \
  --name "iam-admin" \
  --description "System administrator role with full access to IAM operations including role assignments, resources, and roles" \
  --permission "iam.group.role.assign" \
  --permission "iam.group.role.list" \
  --permission "iam.group.role.unassign" \
  --permission "iam.auth.check-access:authorization" \
  --permission "iam.user.create:USER" \
  --permission "iam.user.read:USER" \
  --permission "iam.user.update:USER" \
  --permission "iam.user.delete:USER" \
  --permission "iam.user.list:USER" \
  --permission "iam.user.activate:USER" \
  --permission "iam.user.deactivate:USER" \
  --permission "iam.group.create:GROUP" \
  --permission "iam.group.read:GROUP" \
  --permission "iam.group.update:GROUP" \
  --permission "iam.group.delete:GROUP" \
  --permission "iam.group.list:GROUP" \
  --permission "iam.group.member.add:GROUP" \
  --permission "iam.group.member.remove:GROUP" \
  --permission "iam.group.member.list:GROUP" \
  --permission "iam.role-assignment.create:iam" \
  --permission "iam.role-assignment.read:iam" \
  --permission "iam.role-assignment.update:iam" \
  --permission "iam.role-assignment.delete:iam" \
  --permission "iam.role.create:iam" \
  --permission "iam.role.read:iam" \
  --permission "iam.role.update:iam" \
  --permission "iam.role.delete:iam" \
  --permission "iam.resource.create:iam" \
  --permission "iam.resource.read:iam" \
  --permission "iam.resource.update:iam" \
  --permission "iam.resource.delete:iam" \
  --permission "iam.authorization.check:iam" \
  --non-interactive
```

## Option 2: Run the Script

```bash
cd /Users/alokpandey/helios-infra/helios-admin-cli

# Make sure environment variables are set first
export AZURE_CLIENT_ID="<your-qa-admin-sp-client-id>"
export AZURE_CLIENT_SECRET="<your-qa-admin-sp-client-secret>"

# Run the script from IAM repo
bash /Users/alokpandey/IAM/qcell-admin-cli/create-iam-admin-role-qa.sh
```

## Verify Role Creation

```bash
# List all roles to verify iam-admin was created
poetry run helios-admin-cli role list | grep iam-admin
```

## Permission Breakdown

The `iam-admin` role includes **33 permissions** across 7 categories:

### 1. User Management (7 permissions)
- iam.user.create:USER
- iam.user.read:USER
- iam.user.update:USER
- iam.user.delete:USER
- iam.user.list:USER
- iam.user.activate:USER
- iam.user.deactivate:USER

### 2. Group Management (8 permissions)
- iam.group.create:GROUP
- iam.group.read:GROUP
- iam.group.update:GROUP
- iam.group.delete:GROUP
- iam.group.list:GROUP
- iam.group.member.add:GROUP
- iam.group.member.remove:GROUP
- iam.group.member.list:GROUP

### 3. Group Role Management (3 permissions)
- iam.group.role.assign
- iam.group.role.list
- iam.group.role.unassign

### 4. Role Assignment Management (4 permissions)
- iam.role-assignment.create:iam
- iam.role-assignment.read:iam
- iam.role-assignment.update:iam
- iam.role-assignment.delete:iam

### 5. Role Management (4 permissions)
- iam.role.create:iam
- iam.role.read:iam
- iam.role.update:iam
- iam.role.delete:iam

### 6. Resource Hierarchy Management (4 permissions)
- iam.resource.create:iam
- iam.resource.read:iam
- iam.resource.update:iam
- iam.resource.delete:iam

### 7. Authorization (2 permissions)
- iam.auth.check-access:authorization
- iam.authorization.check:iam

## Notes

- This creates a **system role** (not tenant-specific)
- The role will also be created as an **Azure AD App Role** for JWT token claims
- After creation, you can assign this role to service principals or users


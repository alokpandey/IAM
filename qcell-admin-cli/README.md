# QCell Admin CLI

Command-line tool for managing the QCell Helios IAM platform with Azure AD integration.

## Overview

QCell Admin CLI automates the complete lifecycle management of:

1. **Service Principals** - For DevOps automation, CI/CD pipelines, and system integration
2. **AI Agent Principals** - For AI-powered chatbots and customer support assistants
3. **Organization Hierarchies** - For customer onboarding with resource hierarchy and admin users
4. **Roles & Permissions** - For managing access control across the platform
5. **OBO Token Flows** - For setting up On-Behalf-Of authentication chains between microservices

### Key Features

- Hybrid Scope Support - Manage both customer-scoped and system-scoped service principals
- Complete Lifecycle - Create, list, get, and revoke service principals
- Dual Management - Synchronizes between Azure AD and QCell IAM database
- Compensating Transactions - Automatic rollback on failures
- Role-Based Access - Assign customer or system roles during creation
- Interactive & Non-Interactive - Supports both modes for flexibility
- Secure Credentials - Client secrets saved to JSON files, never logged
- Multi-Tenant - Supports workforce and customer tenants

## Installation

### 1. Clone the Repository

```bash
git clone <repository-url>
cd qcell-admin-cli
```

### 2. Run Installation Script

```bash
chmod +x install.sh
./install.sh
```

The installation script will:
- Check Python 3.9+ is installed
- Install Poetry if not present
- Install all dependencies
- Create .env file from template
- Verify installation

### 3. Configure Credentials

Edit the .env file with your Azure AD credentials:

```bash
# azure ad configuration (workforce tenant)
AZURE_TENANT_ID=f31dc09f-b3a3-4fe5-92bd-f91499994fc4
AZURE_CLIENT_ID=your-admin-sp-client-id-here
AZURE_CLIENT_SECRET=your-client-secret-here

# iam service configuration
IAM_API_CLIENT_ID=your-iam-api-client-id-here
QCELL_IAM_URL=https://helios-dev-apim.azure-api.net/iam/v1
```

Important: Get your AZURE_CLIENT_SECRET from your administrator. Never commit this file to git.

### 4. Verify Installation

Test the CLI:

```bash
poetry run qcell-admin-cli --help
```

You should see the CLI help menu with all available commands.

### 5. Using the CLI

You have two options to run CLI commands:

Option 1: Activate Poetry environment (recommended)
```bash
source $(poetry env activate)
poetry run qcell-admin-cli --help
```

Option 2: Use 'poetry run' prefix
```bash
poetry run qcell-admin-cli --help
```

## Prerequisites

### Required Software

- Python 3.9 or higher
- Poetry (installed automatically by install.sh)

### Required Permissions

You need one of these roles in Azure AD:
- Global Administrator
- Application Administrator

Contact your Azure AD administrator if you don't have these permissions.

## Usage

All commands use the format: `poetry run qcell-admin-cli <command> <subcommand> [options]`

Note: If you activated the Poetry environment with `source $(poetry env activate)`, you can omit the `poetry run` prefix.

### Authentication

The CLI uses service principal authentication configured in .env:

```bash
AZURE_CLIENT_ID=your-admin-sp-client-id
AZURE_CLIENT_SECRET=your-admin-sp-secret
AZURE_TENANT_ID=your-tenant-id
```

This service principal must have Application Administrator or Global Administrator role.

## Service Principal Commands

### 1. Create Service Principal

Creates a new service principal in Azure AD and registers it in QCell IAM.

#### Interactive Mode (Recommended for first-time users)

```bash
poetry run qcell-admin-cli sp create
```

The CLI will prompt you for:
- Name (e.g., "devops-pipeline-sp")
- Description (optional)
- Scope (customer or system)
- Tenant ID (for customer scope)
- Roles (select from available roles)

#### Non-Interactive Mode (For automation)

Customer-Scoped Service Principal:
```bash
poetry run qcell-admin-cli sp create \
  --name "customer-devops-sp" \
  --description "DevOps automation for customer tenant" \
  --scope customer \
  --tenant-id "0b266a3c-7b21-40c8-85db-3b4550929da8" \
  --role "device.operator" \
  --role "customer.read" \
  --non-interactive
```

System-Scoped Service Principal:
```bash
poetry run qcell-admin-cli sp create \
  --name "system-admin-sp" \
  --description "Platform-wide administration" \
  --scope system \
  --role "platform.admin" \
  --non-interactive
```

#### Output

```
============================================================
Service Principal Created Successfully!
============================================================

App ID (Client ID):     3050b631-a0c0-450f-967e-e4523de79877
Object ID:              af2e885d-38cb-44a7-b3dc-9dc329e41951
Tenant ID:              f31dc09f-b3a3-4fe5-92bd-f91499994fc4
Client Secret:          x0x8Q~JP...BblD (copy now - won't show again)
Secret Expires:         2028-02-18

Assigned Roles:
  - platform.admin

============================================================

Credentials saved to: ./my-sp-credentials.json
```

Important: The client secret is shown only once. Save the credentials file securely.

### 2. List Service Principals

Lists all service principals with filtering options.

#### List All Service Principals

```bash
poetry run qcell-admin-cli sp list
```

#### Filter by Scope

```bash
# show only system-scoped service principals
poetry run qcell-admin-cli sp list --scope system

# show only customer-scoped service principals
poetry run qcell-admin-cli sp list --scope customer
```

#### Filter by Tenant

```bash
# show customer SPs + system SPs for a specific tenant
poetry run qcell-admin-cli sp list --tenant-id "0b266a3c-7b21-40c8-85db-3b4550929da8"
```

#### Output

```
Service Principals

Name                    Scope      Type       Client ID                              Roles
-----------------------------------------------------------------------------------------------------------
devops-pipeline-sp      customer   service    a1b2c3d4-...                          device.operator, cus...
system-admin-sp         system     service    e5f6g7h8-...                          platform.admin

Total: 2 service principal(s)
```

### 3. Get Service Principal Details

Retrieves detailed information about a specific service principal.

```bash
poetry run qcell-admin-cli sp get <client-id>
```

Example:

```bash
poetry run qcell-admin-cli sp get 3050b631-a0c0-450f-967e-e4523de79877
```

### 4. Revoke Service Principal

Permanently deletes a service principal from both QCell IAM and Azure AD.

```bash
poetry run qcell-admin-cli sp revoke <client-id>
```

#### With Confirmation Prompt

```bash
poetry run qcell-admin-cli sp revoke 3050b631-a0c0-450f-967e-e4523de79877
```

The CLI will ask for confirmation before deletion.

#### Force Delete (No Confirmation)

```bash
poetry run qcell-admin-cli sp revoke 3050b631-a0c0-450f-967e-e4523de79877 --force
```

#### What Happens

1. Service principal is soft-deleted from QCell IAM database
2. App registration is deleted from Azure AD
3. Service principal is deleted from Azure AD
4. All role assignments are removed

Warning: This action is permanent and cannot be undone.

## AI Agent Commands

### Create AI Agent Principal

Creates an AI agent with Microsoft Graph API permissions for reading user/directory data.

#### Interactive Mode

```bash
poetry run qcell-admin-cli ai create
```

#### Non-Interactive Mode

```bash
poetry run qcell-admin-cli ai create \
  --name "support-chatbot" \
  --description "Customer support AI assistant" \
  --scope customer \
  --tenant-id "0b266a3c-7b21-40c8-85db-3b4550929da8" \
  --role "customer.read" \
  --role "user.read" \
  --non-interactive
```

#### Differences from Service Principals

| Feature | Service Principal | AI Agent |
|---------|------------------|----------|
| Secret Expiration | 24 months | 12 months |
| Graph API Permissions | None | User.Read.All, Directory.Read.All, Group.Read.All |
| Admin Consent | Not required | Automatically granted |
| Recommended Roles | Any | Read-only roles |

## Role Management Commands

### 1. Create Role

Creates a new role in the IAM database and Azure AD app registration.

#### Interactive Mode

```bash
poetry run qcell-admin-cli role create
```

The CLI will prompt you for:
- Role name
- Description
- Permissions (format: action:resource, e.g., device.read:DEVICE)
- Tenant ID (optional, for tenant-specific roles)
- Applicable scopes (optional, for tenant-specific roles)

#### Non-Interactive Mode - System Role

```bash
poetry run qcell-admin-cli role create \
  --name "my-custom-role" \
  --description "Custom role for device management" \
  --permission "device.read:DEVICE" \
  --permission "device.write:DEVICE"
```

#### Non-Interactive Mode - Tenant-Specific Role

```bash
poetry run qcell-admin-cli role create \
  --name "tenant-device-manager" \
  --description "Tenant-specific device management role" \
  --permission "device.read:DEVICE" \
  --permission "device.write:DEVICE" \
  --tenant-id "0b266a3c-7b21-40c8-85db-3b4550929da8" \
  --scopes '["ORGANIZATION","COUNTRY","SITE"]'
```

#### What Happens

1. Role is created in IAM database
2. App role is created in Azure AD (appears in JWT tokens)
3. Role can be assigned to service principals and AI agents

Note: System roles (no tenant-id) do not require applicableScopes. Tenant-specific roles require both tenant-id and scopes.

### 2. List Roles

Lists all roles from the IAM service.

#### List All Roles

```bash
poetry run qcell-admin-cli role list
```

#### Filter by Scope

```bash
poetry run qcell-admin-cli role list --scope ORGANIZATION
```

#### Output

```
Found 36 role(s):

Role Name                      System   Description
------------------------------------------------------------------------------------------
organization-admin             Yes      Full administrative access to organization
device-viewer                  Yes      Read-only access to devices
my-custom-role                 Yes      Custom role for device management
tenant-device-manager          No       Tenant-specific device management role
```

## General Commands

### Show Version

```bash
poetry run qcell-admin-cli --version
```

### Show Help

```bash
# general help
poetry run qcell-admin-cli --help

# service principal commands help
poetry run qcell-admin-cli sp --help

# ai agent commands help
poetry run qcell-admin-cli ai --help

# role management commands help
poetry run qcell-admin-cli role --help

# hierarchy management commands help
poetry run qcell-admin-cli hierarchy --help
```

## Hierarchy Management Commands

The CLI provides commands for managing organization hierarchies with resources and admin users.

### Create Organization with Hierarchy

Create a new organization (customer), resource hierarchy (regions and sites), and optionally an admin user:

```bash
# Generate a template
poetry run qcell-admin-cli hierarchy template > my-org.json

# Edit the JSON file, then create
poetry run qcell-admin-cli hierarchy create --file my-org.json

# Dry-run first to validate
poetry run qcell-admin-cli hierarchy create --file my-org.json --dry-run
```

**Example JSON:**
```json
{
  "organization": {
    "organizationKey": "acme-corp",
    "organizationName": "ACME Corporation"
  },
  "hierarchy": [
    {
      "level": "region",
      "key": "north-america",
      "name": "North America",
      "parentKey": null
    },
    {
      "level": "site",
      "key": "site-ny-01",
      "name": "New York Site 01",
      "parentKey": "north-america"
    }
  ],
  "adminUser": {
    "email": "admin@acme-corp.com",
    "displayName": "ACME Administrator",
    "accountEnabled": true
  }
}
```

### View Hierarchy

View an existing organization's hierarchy and users:

```bash
poetry run qcell-admin-cli hierarchy view acme-corp
```

### Delete Hierarchy

Delete an organization and all its resources:

```bash
poetry run qcell-admin-cli hierarchy delete acme-corp

# Skip confirmation prompt
poetry run qcell-admin-cli hierarchy delete acme-corp --force
```

**📖 For detailed hierarchy documentation, see:** [HIERARCHY-COMMANDS.md](./HIERARCHY-COMMANDS.md)


## Understanding Scopes

QCell IAM supports two types of service principal scopes:

### Customer Scope

- Purpose: Access limited to a specific customer tenant
- Tenant ID: Required (must specify which customer)
- Use Cases:
  - Customer-specific DevOps automation
  - Customer portal integrations
  - Customer data exports
- Isolation: Cannot access other customers' data

### System Scope

- Purpose: Platform-wide access across all customers
- Tenant ID: Not required (NULL in database)
- Use Cases:
  - Platform administration
  - Cross-tenant reporting
  - System monitoring and health checks
- Permissions: Highest level of access

Example:

```bash
# customer scope - can only access tenant 0b266a3c-...
poetry run qcell-admin-cli sp create \
  --scope customer \
  --tenant-id "0b266a3c-7b21-40c8-85db-3b4550929da8"

# system scope - can access all tenants
poetry run qcell-admin-cli sp create \
  --scope system
```


## Available Roles

The CLI dynamically fetches roles from the QCell IAM service. The IAM service includes 22 pre-defined system roles for hierarchical RBAC:

### Administrative Roles

| Role | Description | Applicable Scopes |
|------|-------------|-------------------|
| organization-admin | Full administrative access to organization and all child resources | ORGANIZATION |
| country-admin | Full administrative access to country and all child resources | ORGANIZATION, COUNTRY |
| region-admin | Full administrative access to region and all child resources | ORGANIZATION, COUNTRY, REGION |
| site-admin | Full administrative access to site and all child resources | ORGANIZATION, COUNTRY, REGION, SITE |

### Viewer Roles

| Role | Description | Applicable Scopes |
|------|-------------|-------------------|
| organization-viewer | Read-only access to organization and all child resources | ORGANIZATION |
| country-viewer | Read-only access to country and all child resources | ORGANIZATION, COUNTRY |
| region-viewer | Read-only access to region and all child resources | ORGANIZATION, COUNTRY, REGION |
| site-viewer | Read-only access to site and all child resources | ORGANIZATION, COUNTRY, REGION, SITE |

### Device-Specific Roles

| Role | Description | Applicable Scopes |
|------|-------------|-------------------|
| chiller-admin | Full administrative access to Chiller devices | ORGANIZATION, COUNTRY, REGION, SITE, DEVICE |
| chiller-viewer | Read-only access to Chiller devices | ORGANIZATION, COUNTRY, REGION, SITE, DEVICE |
| crac-admin | Full administrative access to CRAC devices | ORGANIZATION, COUNTRY, REGION, SITE, DEVICE |
| crac-viewer | Read-only access to CRAC devices | ORGANIZATION, COUNTRY, REGION, SITE, DEVICE |
| ups-admin | Full administrative access to UPS devices | ORGANIZATION, COUNTRY, REGION, SITE, DEVICE |
| ups-viewer | Read-only access to UPS devices | ORGANIZATION, COUNTRY, REGION, SITE, DEVICE |
| pdu-admin | Full administrative access to PDU devices | ORGANIZATION, COUNTRY, REGION, SITE, DEVICE |
| pdu-viewer | Read-only access to PDU devices | ORGANIZATION, COUNTRY, REGION, SITE, DEVICE |

### Operational Roles

| Role | Description | Applicable Scopes |
|------|-------------|-------------------|
| facility-manager | Manage facility operations and site-level resources | ORGANIZATION, COUNTRY, REGION, SITE |
| datacenter-technician | Technical operations for datacenter equipment | ORGANIZATION, COUNTRY, REGION, SITE, DEVICE |
| device-operator | Operate and control devices | ORGANIZATION, COUNTRY, REGION, SITE, DEVICE |
| device-viewer | Read-only access to all device types | ORGANIZATION, COUNTRY, REGION, SITE, DEVICE |

### System Roles

| Role | Description | Applicable Scopes |
|------|-------------|-------------------|
| iam-admin | Full IAM administration including role and permission management | N/A (system-scoped) |
| service-principal | Basic service principal role for API access | N/A (system-scoped) |

Note: If the IAM service is unavailable, the CLI uses a default role list as fallback.

## Credentials and Security

### Credential File Format

When you create a service principal, credentials are saved to a JSON file:

Filename: <name>-credentials.json

Content:
```json
{
  "name": "devops-pipeline-sp",
  "type": "service",
  "client_id": "3050b631-a0c0-450f-967e-e4523de79877",
  "client_secret": "x0x8Q~JP...BblD",
  "tenant_id": "f31dc09f-b3a3-4fe5-92bd-f91499994fc4",
  "object_id": "af2e885d-38cb-44a7-b3dc-9dc329e41951",
  "roles": ["device.operator", "customer.read"],
  "created_at": "2026-02-28T10:30:00Z",
  "secret_expires": "2028-02-18T10:30:00Z"
}
```

### Secret Expiration

| Type | Expiration | Renewal Process |
|------|-----------|-----------------|
| Service Principal | 24 months | Create new secret in Azure Portal |
| AI Agent | 12 months | Create new secret in Azure Portal |

Tip: Set calendar reminders 30 days before expiration.

## How It Works

### Create Flow (Compensating Transaction Pattern)

```
1. Admin Authentication
   |
2. Create in Azure AD
   |- App Registration
   |- Service Principal
   |- Client Secret
   |
3. Register in QCell IAM
   |- ServicePrincipals table
   |- ServicePrincipalRoles table
   |
4. Success

If Step 3 fails -> Automatic rollback deletes from Azure AD
```

### Revoke Flow (Dual-Delete)

```
1. Fetch SP details from IAM
   |
2. Soft-delete from IAM database
   |
3. Delete from Azure AD
   |- Delete App Registration
   |- Delete Service Principal
   |
4. Success
```

### List Flow (Hybrid Scope Query)

```
1. Determine filter (scope/tenant)
   |
2. Query IAM database
   |- If tenant-id: customer SPs + system SPs
   |- If scope=customer: customer SPs only
   |- If scope=system: system SPs only
   |
3. Format and display table
```

## Troubleshooting

### Error: "Please configure Azure AD credentials in .env file"

Cause: Missing or incomplete .env file

Solution:
```bash
# check if .env exists
ls -la .env

# if missing, copy from example
cp .env.example .env

# edit with your credentials
nano .env
```

### Error: "Failed to authenticate with Azure AD"

Cause: Invalid client secret or client ID

Solution:
1. Verify credentials in Azure Portal
2. Check that the service principal has not expired
3. Ensure the client secret is correct (no extra spaces)

### Error: "You must be an Application Administrator or Global Administrator"

Cause: Your admin service principal lacks required permissions

Solution:
Contact your Azure AD administrator to grant the service principal one of these roles:
- Application Administrator
- Global Administrator

### Error: "404 Client Error: Resource Not Found"

Cause: IAM service URL is incorrect or service is down

Solution:
```bash
# check IAM service URL in .env
cat .env | grep QCELL_IAM_URL

# verify service is running
curl https://helios-dev-apim.azure-api.net/iam/v1/health

# update URL if needed
QCELL_IAM_URL=https://helios-dev-apim.azure-api.net/iam/v1
```

## OBO (On-Behalf-Of) Token Flow Commands

The CLI provides automated setup for OBO authentication chains between microservices.

### Setup Complete OBO Chain

Creates app registrations for a 3-service OBO chain (Orchestrator → AI Agent → Object Store):

```bash
poetry run qcell-admin-cli obo setup \
  --orchestrator "helios-orchestrator" \
  --ai-agent "helios-ai-agent-service" \
  --object-store "helios-object-store-service" \
  --tenant-id "your-tenant-id" \
  --output "obo-config.json"
```

This command automatically:
1. Creates 3 app registrations in Azure AD
2. Sets Application ID URIs (`api://{app-id}`)
3. Exposes `access_as_user` scopes for each service
4. Configures delegated permissions:
   - Orchestrator → AI Agent
   - Orchestrator → Microsoft Graph (User.Read)
   - AI Agent → Object Store
5. Grants admin consent for all permissions
6. Creates client secrets for all services
7. Saves complete configuration to JSON file

**Output**: `obo-config.json` with all app IDs, URIs, and client secrets

⚠️ **IMPORTANT**: The output file contains sensitive secrets. Never commit it to version control!

For detailed OBO setup instructions and testing, see [OBO Setup Guide](../docs/OBO_SETUP_GUIDE.md).

## Troubleshooting

### Warning: "Could not fetch roles from IAM service"

Cause: IAM service is temporarily unavailable

Impact: CLI will use default role list as fallback

Solution: This is expected during development. The CLI will still work with default roles.

### Error: "Service principal already exists"

Cause: A service principal with the same name already exists

Solution:
```bash
# list existing service principals
poetry run qcell-admin-cli sp list

# use a different name or revoke the existing one
poetry run qcell-admin-cli sp revoke <client-id>
```

### Error: "Connection refused" or "Network error"

Cause: Cannot reach IAM service or Azure AD

Solution:
1. Check internet connection
2. Verify firewall/VPN settings
3. Confirm APIM gateway is accessible:
   ```bash
   curl -I https://helios-dev-apim.azure-api.net
   ```

### CLI Command Not Found

Cause: Poetry environment not activated

Solution:
```bash
# activate poetry shell
poetry shell

# verify installation
poetry run qcell-admin-cli --version
```

## License

Copyright 2026 QCell. All rights reserved.


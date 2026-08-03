# IAM - Identity and Access Management Service

The IAM service is a centralized authentication and authorization facade for the Helios Energy Platform. It acts as the single point of integration with Azure AD, ensuring that no other service in the platform communicates directly with Azure AD.

## Overview

The IAM service provides a unified interface for authentication, authorization, and access management across the Helios platform. All services must use IAM for obtaining and validating tokens, checking permissions, and managing role-based access control instead of calling Azure AD directly. This architectural pattern ensures consistent security policies, centralized audit logging, and simplified Azure AD integration management.

## Key Responsibilities

- Service principal token issuance for service-to-service authentication
- JWT token validation for both user tokens and service principal tokens
- On-Behalf-Of token exchange for preserving user context across service boundaries
- User management and customer isolation via Azure AD extension attributes
- Hierarchical role-based access control with resource hierarchy
- Permission-based authorization with fine-grained access control
- Role assignment management with scope validation
- Comprehensive audit logging for all security-critical operations
- Centralized Azure AD integration point for the entire platform

## Technology Stack

- Java 21
- Spring Boot 3.2.2
- Spring Security with OAuth2 Resource Server
- Azure Identity SDK for Managed Identity support
- Microsoft Graph SDK for Azure AD operations
- Microsoft Fabric SQL Database with Flyway migrations
- HikariCP connection pooling
- Caffeine cache for token validation
- Resilience4j for retry and circuit breaker patterns
- Open Policy Agent (OPA) for policy-based authorization
- AspectJ for permission-based access control

## Architecture

### Two-Tenant Azure AD Setup

The platform uses a two-tenant architecture:

- Workforce Tenant: For Qcell employees and service principals (qcellsces.onmicrosoft.com)
- External Tenant: For customer users via CIAM (heliosexternaldev.onmicrosoft.com)

### IAM as Azure AD Facade

IAM is the only service that communicates with Azure AD. All other services must call IAM endpoints for authentication and token validation. This pattern provides:

- Centralized security policy enforcement
- Simplified Azure AD credential management
- Consistent audit logging across all services
- Easier migration if authentication providers change
- Reduced Azure AD API rate limit exposure

## Deployment Architecture

The IAM service is deployed on Azure Kubernetes Service (AKS) in a private cluster configuration with the following components:

### Infrastructure

- AKS Cluster: helios-dev-aks-cluster (Private, Kubernetes 1.32.6)
- Namespace: iam-system
- Replicas: 2 pods
- Internal Load Balancer: 10.120.6.123
- VNet: helios-aks-dev-vnet (10.120.0.0/16)

### API Management

- APIM: helios-dev-apim (Internal VNet Mode)
- Private IP: 10.120.16.4
- Gateway URL: https://helios-dev-apim.azure-api.net/iam/v1

### Secret Management

All sensitive credentials are stored in Azure Key Vault and automatically synchronized to Kubernetes pods:

- Key Vault: kv-helios-dev-iam-0c2402
- Secrets: Azure AD client secret, Fabric SQL Database password
- CSI Driver: Azure Key Vault CSI driver with SecretProviderClass (iam-service-kv-sync)
- Mount Path: /mnt/secrets-store
- Auto-sync: Secrets synced to Kubernetes secret (iam-service-secrets)
- RBAC: AKS kubelet identity granted Key Vault Secrets User role

### Database

- Type: Microsoft Fabric SQL Database
- Name: sqldb-helios-dev-iam
- Authentication: Azure AD authentication
- Schema: UUID primary keys, PascalCase columns

### Azure AD Integration

- External Tenant: heliosexternaldev.onmicrosoft.com (f31dc09f-b3a3-4fe5-92bd-f91499994fc4)
- IAM App Registration: bca3e3f4-473a-49da-9631-6e7b3aba7b4a
- Weather Service App: dfa967d1-136a-451e-930d-9df6b6a0c79e (for OBO flow)

## API Endpoints

### Authentication

- POST /auth/token - Get service principal token (public endpoint)
- POST /auth/validate - Validate JWT token
- POST /auth/token/obo - Exchange user token for downstream service token (On-Behalf-Of flow)

### Customer Management

- GET /customers - Get all customers
- GET /customers/{tenantId} - Get customer by tenant ID
- POST /customers - Create new customer
- PUT /customers/{tenantId} - Update customer
- DELETE /customers/{tenantId} - Delete customer

### User Management

- GET /users?tenantId={id} - Get all users for a customer
- GET /users/{userId}?tenantId={id} - Get user by ID
- GET /users/email/{email}?tenantId={id} - Get user by email
- POST /users?tenantId={id} - Create new user
- PUT /users/{userId}?tenantId={id} - Update user
- DELETE /users/{userId}?tenantId={id} - Delete user

### Service Principal Management

- GET /service-principals - List all service principals
- GET /service-principals/{clientId} - Get service principal by client ID
- POST /service-principals - Register new service principal
- DELETE /service-principals/{clientId} - Delete service principal

### Role Management

- GET /roles - Get all roles (public endpoint, returns system roles when no tenantId provided)
- POST /roles - Create new role (requires iam.role.create permission)

### Role Assignment Management

- GET /role-assignments/user/{userId}?tenantId={id} - Get all role assignments for a user
- GET /role-assignments/resource/{resourceId}?tenantId={id} - Get all role assignments for a resource
- GET /role-assignments/{assignmentId}?tenantId={id} - Get specific role assignment by ID
- POST /role-assignments?tenantId={id} - Assign a role to a user at a specific resource scope
- DELETE /role-assignments/{assignmentId}?tenantId={id} - Revoke a role assignment

### Resource Hierarchy Management

- GET /resources - Get all resources in hierarchy
- GET /resources/{resourceId} - Get specific resource by ID
- POST /resources - Create new resource in hierarchy
- PUT /resources/{resourceId} - Update resource
- DELETE /resources/{resourceId} - Delete resource (soft delete)

### Authorization

- POST /authorize/check - Check if user is authorized to perform action on resource (no permission check)
- POST /authorize/check-batch - Check authorization for multiple resources in single request (no permission check)

### Database Seeding

- POST /seed/hierarchical-rbac - Seed resource hierarchy and role assignments (development only)

### Health and Monitoring

- GET /actuator/health - Health check endpoint
- GET /actuator/info - Application information

## Building and Running

### Prerequisites

- Java 21
- Maven 3.9+
- Docker (for containerization)

### Build

mvn clean package

### Run Locally

mvn spring-boot:run

### Docker Build

docker build -t iam-service:latest .

## Configuration

The service uses environment variables for configuration:

- AZURE_AD_TENANT_ID - Azure AD tenant ID
- AZURE_AD_CLIENT_ID - Application client ID
- AZURE_AD_CLIENT_SECRET - Application client secret (from Key Vault)
- FABRIC_DB_SERVER - Database server hostname
- FABRIC_DB_NAME - Database name
- FABRIC_DB_USERNAME - Database username
- FABRIC_DB_PASSWORD - Database password (from Key Vault)
- APPLICATIONINSIGHTS_SAMPLING_PERCENTAGE - Overrides `sampling.percentage` in `src/main/resources/applicationinsights.json`
- APPLICATIONINSIGHTS_LOG_LEVEL - Controls Application Insights instrumentation logging level

Application Insights note: keep `sampling.percentage` in `src/main/resources/applicationinsights.json` as a numeric JSON value (for example, `25`) for fallback. Do not use shell-style defaults like `${APPLICATIONINSIGHTS_SAMPLING_PERCENTAGE:-25}` in that JSON file.

In production, secrets are automatically mounted from Azure Key Vault via CSI driver.

## Security Features

### Authentication and Token Management

- JWT token validation with signature verification
- Token caching with configurable TTL
- Multi-issuer JWT support (workforce and external tenants)
- Service principal authentication with client credentials flow
- On-Behalf-Of token exchange for user context preservation

### Authorization and Access Control

- Hierarchical role-based access control (RBAC)
- Resource hierarchy with five levels: ORGANIZATION, COUNTRY, REGION, SITE, DEVICE
- Permission-based access control with @RequirePermission annotation
- Role assignment validation with ApplicableScopes checking
- OPA policy engine for complex authorization decisions
- Recursive permission inheritance through resource hierarchy

### Audit and Compliance

- Comprehensive audit logging for all security-critical operations
- Role assignment creation and revocation logging
- Authorization check logging (allowed and denied)
- Authentication event logging
- Resource operation logging
- Correlation ID tracking for distributed tracing

### Infrastructure Security

- Retry logic for Azure AD API calls
- Circuit breaker for fault tolerance
- Secure secret management via Azure Key Vault
- Automatic secret rotation support
- Private AKS cluster with no public endpoints
- API Management provides additional security layer and rate limiting

## RBAC System

### Resource Hierarchy

The IAM service implements a five-level hierarchical resource structure:

1. ORGANIZATION - Top-level organizational unit
2. COUNTRY - Country-level grouping
3. REGION - Regional grouping within a country
4. SITE - Physical site or location
5. DEVICE - Individual devices (CHILLER, CRAC, UPS, PDU)

Permissions granted at higher levels automatically apply to all child resources through recursive inheritance.

### System Roles

The service includes 22 pre-defined system roles:

- Administrative roles: organization-admin, country-admin, region-admin, site-admin
- Viewer roles: organization-viewer, country-viewer, region-viewer, site-viewer
- Device-specific roles: chiller-admin, chiller-viewer, crac-admin, crac-viewer, ups-admin, ups-viewer, pdu-admin, pdu-viewer
- Operational roles: facility-manager, datacenter-technician, device-operator, device-viewer
- System roles: iam-admin, service-principal

### Permission Model

Permissions follow the format: resource.action (e.g., site.write, device.read)

Common actions:
- read - View resource data
- write - Modify resource data
- delete - Remove resources
- control - Control device operations
- configure - Configure device settings
- monitor - Monitor device status

### Role Assignment

Roles can be assigned to users at any level in the resource hierarchy. The ApplicableScopes field on each role defines which resource levels the role can be assigned at. For example:

- site-admin has ApplicableScopes: [ORGANIZATION, COUNTRY, REGION, SITE]
- device-viewer has ApplicableScopes: [ORGANIZATION, COUNTRY, REGION, SITE, DEVICE]

### Authorization Flow

1. User requests access to perform an action on a resource
2. IAM retrieves all role assignments for the user
3. IAM builds resource hierarchy path from target resource to root
4. OPA policy evaluates if any role assignment grants the required permission
5. Permission inheritance is checked through ancestor resources
6. Authorization decision is returned and logged

## Testing

The service includes comprehensive unit tests:

- OpaAuthorizationServiceTest - 34 tests covering authorization logic
- ResourceHierarchyServiceTest - Tests for resource hierarchy operations
- RoleAssignmentServiceTest - Tests for role assignment CRUD operations

Run tests with:

mvn test

Note: For Java 23 compatibility with Mockito, use:

mvn test -Dnet.bytebuddy.experimental=true


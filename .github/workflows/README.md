# GitHub Actions Workflows - IAM Service

## Overview

This directory contains GitHub Actions workflows for the IAM service CI/CD pipeline, following the GitOps deployment pattern used across the Helios platform.

## Workflows

### 1. `ci.yaml` - Continuous Integration

**Purpose:** Validate pull requests before merging

**Triggers:**
- Pull requests to `main` or `develop` branches
- Manual dispatch (`workflow_dispatch`)
- Only when relevant files change (src, pom.xml, Dockerfile, etc.)

**Jobs:**
- **build-and-test:** Builds all shared libraries, main application, and runs tests
- **validate-docker:** Validates Dockerfile syntax and build

**What it does:**
1. Builds shared libraries in order:
   - `iam-common-dtos`
   - `iam-graph-sdk-wrapper`
   - `iam-security-starter`
2. Builds main application
3. Runs unit tests
4. Runs integration tests
5. Uploads test results and build artifacts
6. Validates Dockerfile

---

### 2. `build-deploy-iam.yaml` - Build and Deploy

**Purpose:** Build Docker image and deploy to AKS via GitOps

**Triggers:**
- Push to `main` branch
- Manual dispatch (`workflow_dispatch`)

**Jobs:**

#### Job 1: `build`
- Builds Maven artifacts (shared libraries + main app)
- Builds Docker image in Azure Container Registry
- Tags image with git SHA and `latest`
- Outputs image tag for downstream jobs

#### Job 2: `update-gitops`
- Calls reusable workflow in `helios-gitops` repository
- Updates image tag in GitOps repo
- ArgoCD/Flux automatically deploys to AKS

**Note:** APIM configuration (API definition, JWT policies, backend routing) is managed via Terraform in the `helios-infra` repository, consistent with other Helios platform services.

---

## Required GitHub Secrets

Configure these secrets in your GitHub repository settings:

| Secret Name | Description | Example |
|-------------|-------------|---------|
| `AZURE_CLIENT_ID` | Service Principal Client ID | `9f68f6bc-...` |
| `AZURE_CLIENT_SECRET` | Service Principal Secret | `***` |
| `AZURE_SUBSCRIPTION_ID` | Azure Subscription ID | `a6498579-...` |
| `AZURE_TENANT_ID` | Azure AD Tenant ID | `f31dc09f-...` |
| `ACR_LOGIN_SERVER` | ACR Login Server | `heliosdevaksregistry.azurecr.io` |
| `GITOPS_APP_ID` | GitHub App ID for GitOps | `123456` |
| `GITOPS_APP_PRIVATE_KEY` | GitHub App Private Key | `-----BEGIN RSA...` |

---

## Workflow Execution Flow

```
Developer creates PR
        ↓
CI Workflow runs (ci.yaml)
  - Build shared libraries
  - Build main app
  - Run tests
  - Validate Docker
        ↓
PR approved & merged to main
        ↓
Build-Deploy Workflow runs (build-deploy-iam.yaml)
        ↓
Job 1: Build
  - Build Maven artifacts
  - Build Docker image in ACR
  - Tag: sha-abc123, latest
        ↓
Job 2: Update GitOps
  - Update helios-gitops repo
  - ArgoCD/Flux deploys to AKS
        ↓
IAM Service deployed ✓

Note: APIM is managed via Terraform in helios-infra
```

---

## Testing Workflows Locally

### Using `act` (Advanced)

Install `act` to run GitHub Actions locally:

```bash
# macOS
brew install act
```

---

## Key Differences from Azure DevOps

| Azure DevOps | GitHub Actions |
|--------------|----------------|
| `azure-pipelines.yml` | `.github/workflows/*.yaml` |
| Service Connections | GitHub Secrets |
| Stages → Jobs → Steps | Jobs → Steps |
| `task: Maven@3` | `actions/setup-java` + `mvn` |
| `task: Docker@2` | `docker/build-push-action` or `az acr build` |
| `task: Kubernetes@1` | `azure/k8s-set-context` + `kubectl` |

---

## GitOps Pattern

This workflow follows the GitOps deployment pattern:

1. **Build workflow** builds Docker image and pushes to ACR
2. **GitOps workflow** updates image tag in `helios-gitops` repository
3. **ArgoCD/Flux** detects change and deploys to AKS

APIM configuration is managed separately via Terraform in `helios-infra`.

**Benefits:**
- Declarative infrastructure
- Git as single source of truth
- Automated deployments
- Easy rollbacks
- Audit trail

---

## Troubleshooting

### Workflow fails at Maven build
- Check that all shared libraries are present
- Verify Java 21 is configured
- Check Maven cache

### Workflow fails at Docker build
- Verify Dockerfile exists and is valid
- Check ACR credentials
- Ensure platform is `linux/amd64`

### Workflow fails at GitOps update
- Verify `GITOPS_APP_ID` and `GITOPS_APP_PRIVATE_KEY` secrets
- Check that `iam-service` is configured in GitOps repo
- Verify environment name is `dev`

### APIM configuration issues
- APIM is managed via Terraform in the `helios-infra` repository
- OpenAPI spec and policy changes go through `helios-infra` PRs
- See `terraform/envs/helios-dev/apim-apis/iam-api/` in helios-infra

---

## Validation Checklist

Before pushing workflows to production:

- [ ] All YAML syntax validated
- [ ] All required files exist
- [ ] All GitHub secrets configured
- [ ] Maven build tested locally
- [ ] Docker build tested locally
- [ ] GitOps integration confirmed
- [ ] Azure resources verified
- [ ] Runner availability confirmed
- [ ] Validation script passes

---

## Maintenance

### Updating Workflows

1. Make changes to workflow files
2. Test in a feature branch first
4. Create PR and verify CI workflow runs
5. Merge to `main` after approval

### Adding New Jobs

1. Add job definition to appropriate workflow
2. Update job dependencies (`needs:`)
3. Add required secrets if needed
4. Update this README
5. Update this README

---

## Support

For issues or questions:
- Check validation script output
- Review workflow logs in GitHub Actions tab
- Check Azure resources (ACR, AKS, APIM)
- Verify GitOps repository configuration

---

**Last Updated:** 2026-03-12  
**Maintained by:** QCell IAM Team

# Testing CI workflow

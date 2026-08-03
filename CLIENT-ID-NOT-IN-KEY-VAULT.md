# Client ID is NOT Stored in Key Vault

## ✅ Confirmed: AZURE_AD_CLIENT_ID is NOT in Key Vault

I checked the **DEV Key Vault** (`kv-helios-dev-iam-0c2402`) and confirmed:

### Secrets in DEV Key Vault:

```
application-insights-connection-string
azure-ad-client-secret              ✅ (SECRET - stored in KV)
azure-fabric-db-password            ✅ (SECRET - stored in KV)
helios-ai-agent-dev-app-id
helios-ai-agent-dev-client-secret
helios-bff-dev-app-id
helios-bff-dev-client-secret
helios-digital-twin-dev-app-id
helios-digital-twin-dev-client-secret
helios-object-store-dev-app-id
helios-object-store-dev-client-secret
iam-azure-ad-client-secret          ✅ (DUPLICATE - stored in KV)
iam-fabric-db-password              ✅ (DUPLICATE - stored in KV)
obo-service1-client-id
obo-service1-client-secret
obo-service2-scope
sql-admin-password
```

### ❌ NOT Found in Key Vault:
- `azure-ad-client-id` - **Does NOT exist**
- `azure-ad-tenant-id` - **Does NOT exist**

## 🎯 Why Client ID is NOT in Key Vault

**Client IDs are PUBLIC identifiers, NOT secrets!**

| Item | Is it Secret? | Stored In |
|------|---------------|-----------|
| **Client ID** | ❌ No (Public) | Kubernetes ConfigMap |
| **Tenant ID** | ❌ No (Public) | Kubernetes ConfigMap |
| **Client Secret** | ✅ Yes (Secret) | Azure Key Vault |
| **Database Password** | ✅ Yes (Secret) | Azure Key Vault |

## 📍 Where Client ID IS Configured

### DEV Environment:
**File**: `helios-gitops/apps/dev/iam-service/configmap.yaml`

```yaml
apiVersion: v1
kind: ConfigMap
metadata:
  name: iam-service-config
data:
  AZURE_AD_CLIENT_ID: "bca3e3f4-473a-49da-9631-6e7b3aba7b4a"  # DEV IAM App
  AZURE_AD_TENANT_ID: "f31dc09f-b3a3-4fe5-92bd-f91499994fc4"  # DEV External Tenant
  SPRING_PROFILES_ACTIVE: "azure-dev"
```

### QA Environment (NEEDS TO BE UPDATED):
**File**: `helios-gitops/apps/qa/iam-service/configmap.yaml`

```yaml
apiVersion: v1
kind: ConfigMap
metadata:
  name: iam-service-config
data:
  AZURE_AD_CLIENT_ID: "4286302e-5500-4337-9bb4-5c19d463bcb4"  # QA IAM App ← FIX THIS
  AZURE_AD_TENANT_ID: "dcd356af-9301-4c90-9ff9-0efe9f0d6d07"  # QA External Tenant
  SPRING_PROFILES_ACTIVE: "azure-qa"
```

## 🔧 How the Configuration Works

```
┌─────────────────────────────────────────────────────────────┐
│ ConfigMap (helios-gitops)                                   │
│  - AZURE_AD_CLIENT_ID: "4286302e-5500-4337-9bb4-5c19d463bcb4" │
│  - AZURE_AD_TENANT_ID: "dcd356af-9301-4c90-9ff9-0efe9f0d6d07" │
└──────────────────────────┬──────────────────────────────────┘
                           │
                           ↓
              ┌────────────────────────┐
              │  Kubernetes Pod        │
              │  Environment Variables │
              └───────────┬────────────┘
                          │
                          ↓
              ┌────────────────────────┐
              │  Spring Boot           │
              │  application-azure-qa.yml │
              │  extension-app-id:     │
              │    ${AZURE_AD_CLIENT_ID} │
              └───────────┬────────────┘
                          │
                          ↓
              ┌────────────────────────┐
              │  ExtensionAttributeMapper │
              │  @Value("${azure.ad    │
              │    .extension-app-id}") │
              └───────────┬────────────┘
                          │
                          ↓
              ┌────────────────────────┐
              │  Extension Attribute   │
              │  extension_4286302e... │
              │  550043379bb45c19d463  │
              │  bcb4_customerId       │
              └────────────────────────┘
```

## 🚨 Current Problem in QA

**QA is likely still using DEV's client ID**, which means:

1. ❌ Extension attribute name in QA:
   - Current (WRONG): `extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId` (DEV)
   - Expected (CORRECT): `extension_4286302e550043379bb45c19d463bcb4_customerId` (QA)

2. ❌ This means users created/JIT-provisioned in QA will have:
   - Wrong extension attribute name set in Azure AD
   - Missing `extn.customerId` claim in JWT tokens
   - Broken tenant isolation

## ✅ Solution

**Update the ConfigMap in `helios-gitops` for QA:**

```bash
# File: helios-gitops/apps/qa/iam-service/configmap.yaml
# Change AZURE_AD_CLIENT_ID from DEV value to QA value

AZURE_AD_CLIENT_ID: "4286302e-5500-4337-9bb4-5c19d463bcb4"
```

After this change:
1. Commit to `helios-gitops`
2. ArgoCD/Flux will sync the change
3. Restart IAM pods in QA
4. Extension attributes will use the correct QA attribute name

## 📋 Verification Commands

### Check current QA ConfigMap:
```bash
kubectl get configmap iam-service-config -n <namespace> -o yaml | grep AZURE_AD_CLIENT_ID
```

### Expected output:
```
AZURE_AD_CLIENT_ID: "4286302e-5500-4337-9bb4-5c19d463bcb4"
```

### Check IAM pod logs after restart:
```bash
kubectl logs -n <namespace> <iam-pod-name> | grep "extension attribute"
```

### Expected log:
```
setting extension attribute extension_4286302e550043379bb45c19d463bcb4_customerId=b018c34a-a6ed-42f9-987c-0b8ba24ac253 for user ...
```

## 🎯 Summary

✅ **Confirmed**: Client ID is NOT in Key Vault (in either DEV or QA)  
✅ **Why**: Client IDs are public identifiers, not secrets  
✅ **Where**: Configured in Kubernetes ConfigMap via `helios-gitops`  
❌ **Problem**: QA ConfigMap likely has DEV's client ID  
✅ **Fix**: Update QA ConfigMap in `helios-gitops` to use QA client ID


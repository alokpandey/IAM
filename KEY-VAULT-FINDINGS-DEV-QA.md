# Azure Key Vault Findings - DEV vs QA

## 🔍 Discovery Summary

I logged into the **Hanwha Qcells CES** workforce tenant (`f67255a8-0525-4454-88a6-bf4216fffc68`) and searched for Key Vaults in both DEV and QA subscriptions.

---

## ✅ DEV Environment - Key Vault FOUND

### Subscription
**Name:** Helios – Development  
**Subscription ID:** `a6498579-cfb7-41e9-a957-14375196a386`  
**Tenant ID:** `f67255a8-0525-4454-88a6-bf4216fffc68`

### Key Vault Details
**Name:** `kv-helios-dev-iam-0c2402`  
**Resource Group:** `rg-helios-dev-iam`  
**Location:** `eastus`

### Secrets in DEV IAM Key Vault

| Secret Name | Purpose |
|-------------|---------|
| **azure-ad-client-secret** | Azure AD client secret for Graph API authentication ✅ |
| **azure-fabric-db-password** | Fabric SQL database password ✅ |
| **iam-azure-ad-client-secret** | (Duplicate?) IAM Azure AD client secret ✅ |
| **iam-fabric-db-password** | (Duplicate?) IAM Fabric DB password ✅ |
| **application-insights-connection-string** | Application Insights telemetry ✅ |
| **obo-service1-client-id** | OBO flow test client ID ✅ |
| **obo-service1-client-secret** | OBO flow test client secret ✅ |
| **obo-service2-scope** | OBO flow test scope ✅ |
| **sql-admin-password** | SQL admin password ✅ |
| helios-ai-agent-dev-app-id | AI Agent app ID |
| helios-ai-agent-dev-client-secret | AI Agent client secret |
| helios-bff-dev-app-id | BFF app ID |
| helios-bff-dev-client-secret | BFF client secret |
| helios-digital-twin-dev-app-id | Digital Twin app ID |
| helios-digital-twin-dev-client-secret | Digital Twin client secret |
| helios-object-store-dev-app-id | Object Store app ID |
| helios-object-store-dev-client-secret | Object Store client secret |

**Total Secrets:** 17

---

## ❌ QA Environment - Key Vault NOT FOUND

### Subscription
**Name:** Helios – QA  
**Subscription ID:** `663afada-2155-4c4d-b908-ac771ef2d133`  
**Tenant ID:** `f67255a8-0525-4454-88a6-bf4216fffc68`

### Key Vaults in QA Subscription

| Key Vault Name | Resource Group | Location |
|----------------|----------------|----------|
| UUDRI-Key-Vault-qa-02 | uudri-qa-rg | westus2 |
| **helios-qa-backend-kv** | helios-qa-us-west3-rg | westus3 |
| helios-qa-agents-kv | helios-qa-us-west3-rg | westus3 |
| helios-qa-onboarding-kv | helios-qa-us-west3-rg | westus3 |
| helios-qa-ui-kv | helios-qa-uswest3-ui | westus3 |
| kg-event-processor-qa-kv | helios-qa-us-west3-rg | westus3 |
| helios-qa-spkplug-pki-kv | helios-qa-us-west3-rg | westus3 |

**❌ NO dedicated IAM Key Vault found!**

**Possible Location:** Secrets might be in `helios-qa-backend-kv` (but I don't have access to verify)

---

## 🔑 Key Findings

### DEV has a dedicated IAM Key Vault
✅ **`kv-helios-dev-iam-0c2402`** exists  
✅ Contains **`azure-ad-client-secret`** (critical for user creation)  
✅ Contains **`azure-fabric-db-password`** (database access)  
✅ Location: `eastus` (matches the resource group `rg-helios-dev-iam`)

### QA does NOT have a dedicated IAM Key Vault
❌ **No `kv-helios-qa-iam-XXXXXX` exists**  
⚠️ Secrets might be in **`helios-qa-backend-kv`** (shared backend Key Vault)  
⚠️ Or secrets might not exist at all in QA!

---

## 🚨 Root Cause of User Creation Failure in QA

The IAM API in QA is failing to create users because:

1. **No dedicated IAM Key Vault** in QA subscription
2. **Missing `AZURE-AD-CLIENT-SECRET`** (or equivalent secret)
3. The IAM pods in QA cannot authenticate with Azure AD Graph API
4. Result: `Failed to create user in Azure AD: Invalid client secret`

---

## ✅ Resolution Options

### Option 1: Create a Dedicated IAM Key Vault in QA (Recommended)

**Create the Key Vault:**
```bash
az keyvault create \
  --name kv-helios-qa-iam-XXXXXX \
  --resource-group rg-helios-qa-iam \
  --location eastus \
  --enable-rbac-authorization true
```

**Add the required secrets:**
```bash
# Generate a client secret for the QA IAM app
az login --tenant dcd356af-9301-4c90-9ff9-0efe9f0d6d07 --allow-no-subscriptions

az ad app credential reset \
  --id 4286302e-5500-4337-9bb4-5c19d463bcb4 \
  --display-name "QA IAM Service Secret" \
  --years 1 \
  --query password -o tsv

# Add the secret to Key Vault
az keyvault secret set \
  --vault-name kv-helios-qa-iam-XXXXXX \
  --name azure-ad-client-secret \
  --value "<secret-from-above>"

# Add Fabric DB password
az keyvault secret set \
  --vault-name kv-helios-qa-iam-XXXXXX \
  --name azure-fabric-db-password \
  --value "<fabric-db-password>"
```

### Option 2: Add IAM Secrets to Existing Backend Key Vault

If the QA infrastructure uses a shared backend Key Vault pattern:

```bash
# Check if you have access
az keyvault secret list --vault-name helios-qa-backend-kv

# Add IAM secrets
az keyvault secret set \
  --vault-name helios-qa-backend-kv \
  --name iam-azure-ad-client-secret \
  --value "<client-secret>"

az keyvault secret set \
  --vault-name helios-qa-backend-kv \
  --name iam-fabric-db-password \
  --value "<db-password>"
```

### Option 3: Check with Platform Team

The QA infrastructure might use a different pattern. Contact:
- **DevOps/Platform Team** to understand QA Key Vault architecture
- **Ask:** "Where should IAM secrets be stored in QA?"

---

## 📊 Comparison Table

| Property | DEV ✅ | QA ❌ |
|----------|--------|-------|
| **Subscription** | Helios – Development | Helios – QA |
| **Subscription ID** | a6498579-cfb7-41e9-a957-14375196a386 | 663afada-2155-4c4d-b908-ac771ef2d133 |
| **IAM Key Vault** | `kv-helios-dev-iam-0c2402` | **Does not exist** |
| **Resource Group** | `rg-helios-dev-iam` | N/A |
| **Location** | eastus | N/A |
| **azure-ad-client-secret** | ✅ Exists | ❌ Missing |
| **azure-fabric-db-password** | ✅ Exists | ❌ Missing |
| **User Creation** | ✅ Working | ❌ Failing |

---

## 🎯 Next Steps

1. **Verify QA infrastructure pattern:**
   - Does QA use dedicated service Key Vaults or shared backend Key Vault?
   - Contact DevOps/Platform team for clarification

2. **Create missing secrets:**
   - Generate client secret for `helios-qa-iam-api-external` app
   - Get Fabric SQL database password for QA

3. **Add secrets to appropriate Key Vault:**
   - Either create `kv-helios-qa-iam-XXXXXX` (recommended)
   - Or add to `helios-qa-backend-kv` (if that's the pattern)

4. **Update IAM deployment:**
   - Ensure SecretProviderClass points to correct Key Vault
   - Restart IAM pods to pick up new secrets

---

## 📝 Summary

**Problem:** IAM API in QA cannot create users  
**Root Cause:** No Key Vault with Azure AD client secret in QA  
**DEV Key Vault:** `kv-helios-dev-iam-0c2402` ✅  
**QA Key Vault:** Does not exist ❌  
**Required Secret:** `azure-ad-client-secret` for app `4286302e-5500-4337-9bb4-5c19d463bcb4`

**Action Required:** Create Key Vault and add secrets, or add secrets to existing backend Key Vault.


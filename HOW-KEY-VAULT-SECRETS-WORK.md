# How Azure Key Vault Secrets Are Populated into Environment Variables

## 🔍 Complete Flow Tracing

Based on code analysis and documentation, here's exactly how secrets flow from Azure Key Vault into the IAM service:

---

## 📊 Architecture Overview

```
Azure Key Vault (kv-helios-dev-iam-0c2402)
    ↓
Azure Key Vault CSI Driver (in AKS)
    ↓
SecretProviderClass (iam-service-kv-sync) ← Defined in helios-gitops
    ↓
Volume Mount (/mnt/secrets-store)
    ↓
Kubernetes Secret (iam-service-secrets) ← Auto-synced
    ↓
Pod Environment Variables (AZURE_AD_CLIENT_SECRET, etc.)
    ↓
Spring Boot Application (application.yml reads ${AZURE_AD_CLIENT_SECRET})
    ↓
GraphClientConfig.java (@Value("${azure.ad.client-secret}"))
```

---

## 🎯 **Key Finding: The Key Vault Name DOES NOT Matter!**

### Why?

The Key Vault name is **only configured in the SecretProviderClass**, which lives in the `helios-gitops` repository, **not** in this codebase.

The IAM application code **never** directly references:
- ❌ Key Vault name
- ❌ Key Vault URL
- ❌ How to connect to Key Vault

The application **only** reads environment variables:
- ✅ `AZURE_AD_CLIENT_SECRET`
- ✅ `FABRIC_DB_PASSWORD`
- ✅ etc.

---

## 📝 Step-by-Step Flow

### Step 1: Key Vault (Azure)

**DEV:** `kv-helios-dev-iam-0c2402`  
**QA:** Unknown (doesn't exist as dedicated vault)

Secrets stored:
- `azure-ad-client-secret`
- `azure-fabric-db-password`
- `application-insights-connection-string`
- etc.

### Step 2: SecretProviderClass (helios-gitops)

**Location:** `helios-gitops` repo (not this repo!)

**Example configuration:**
```yaml
apiVersion: secrets-store.csi.x-k8s.io/v1
kind: SecretProviderClass
metadata:
  name: iam-service-kv-sync
  namespace: iam-system
spec:
  provider: azure
  parameters:
    usePodIdentity: "false"
    useVMManagedIdentity: "true"
    userAssignedIdentityID: "<kubelet-managed-identity>"
    keyvaultName: "kv-helios-dev-iam-0c2402"  # ← KEY VAULT NAME HERE
    tenantId: "f67255a8-0525-4454-88a6-bf4216fffc68"
    objects: |
      array:
        - |
          objectName: azure-ad-client-secret
          objectType: secret
          objectAlias: AZURE_AD_CLIENT_SECRET
        - |
          objectName: azure-fabric-db-password
          objectType: secret
          objectAlias: FABRIC_DB_PASSWORD
  secretObjects:
    - secretName: iam-service-secrets
      type: Opaque
      data:
        - objectName: AZURE_AD_CLIENT_SECRET
          key: AZURE_AD_CLIENT_SECRET
        - objectName: FABRIC_DB_PASSWORD
          key: FABRIC_DB_PASSWORD
```

**This is where the Key Vault name is configured!**

### Step 3: Pod Deployment (helios-gitops)

**Location:** `helios-gitops` repo

**Deployment manifest references the SecretProviderClass:**
```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: iam-service
  namespace: iam-system
spec:
  template:
    spec:
      containers:
        - name: iam-service
          image: heliosdevaksregistry.azurecr.io/iam-service:latest
          env:
            - name: AZURE_AD_CLIENT_SECRET
              valueFrom:
                secretKeyRef:
                  name: iam-service-secrets
                  key: AZURE_AD_CLIENT_SECRET
            - name: FABRIC_DB_PASSWORD
              valueFrom:
                secretKeyRef:
                  name: iam-service-secrets
                  key: FABRIC_DB_PASSWORD
      volumes:
        - name: secrets-store
          csi:
            driver: secrets-store.csi.k8s.io
            readOnly: true
            volumeAttributes:
              secretProviderClass: iam-service-kv-sync  # ← References the SecretProviderClass
```

### Step 4: CSI Driver Auto-Sync

The Azure Key Vault CSI Driver:
1. Reads the SecretProviderClass
2. Connects to the Key Vault using the AKS kubelet managed identity
3. Fetches the secrets from Key Vault
4. Mounts them to `/mnt/secrets-store` in the pod
5. **Auto-syncs** them to the Kubernetes Secret `iam-service-secrets`

### Step 5: Kubernetes Secret

The Kubernetes Secret `iam-service-secrets` is created/updated automatically:

```yaml
apiVersion: v1
kind: Secret
metadata:
  name: iam-service-secrets
  namespace: iam-system
type: Opaque
data:
  AZURE_AD_CLIENT_SECRET: <base64-encoded-value>
  FABRIC_DB_PASSWORD: <base64-encoded-value>
```

### Step 6: Pod Environment Variables

The deployment references the secret, and Kubernetes injects the values as environment variables into the pod.

### Step 7: Spring Boot Application

<augment_code_snippet path="src/main/resources/application.yml" mode="EXCERPT">
````yaml
azure:
  ad:
    tenant-id: ${AZURE_AD_TENANT_ID}
    client-id: ${AZURE_AD_CLIENT_ID}
    client-secret: ${AZURE_AD_CLIENT_SECRET}  # ← Reads from env var
````
</augment_code_snippet>

### Step 8: Java Code

<augment_code_snippet path="shared-libraries/iam-graph-sdk-wrapper/src/main/java/com/qcell/iam/graph/config/GraphClientConfig.java" mode="EXCERPT">
````java
@Value("${azure.ad.client-secret}")
private String clientSecret;

@Bean
public ClientSecretCredential clientSecretCredential() {
    return new ClientSecretCredentialBuilder()
            .tenantId(tenantId)
            .clientId(clientId)
            .clientSecret(clientSecret)  // ← Uses the value
            .build();
}
````
</augment_code_snippet>

---

## ✅ Answer to Your Questions

### **Q1: Can the Key Vault name be anything?**

**Yes!** The Key Vault name can be anything, as long as:

1. The SecretProviderClass in `helios-gitops` points to it
2. The AKS kubelet managed identity has `Key Vault Secrets User` role on that vault
3. The secrets inside have the correct names (e.g., `azure-ad-client-secret`)

The IAM application code **never sees** the Key Vault name.

### **Q2: Does it matter?**

**No!** From the application's perspective, it only matters that:

1. The environment variable `AZURE_AD_CLIENT_SECRET` is set
2. The environment variable `FABRIC_DB_PASSWORD` is set

How those values get there (Key Vault, Kubernetes Secret, manual injection, etc.) is transparent to the application.

---

## 🔑 What Matters for QA

For QA to work, you need:

1. **A Key Vault** (can be named anything):
   - `kv-helios-qa-iam-XXXXXX` (recommended pattern)
   - OR `helios-qa-backend-kv` (shared vault)
   - OR any other name

2. **Secrets in that vault**:
   - `azure-ad-client-secret` → Client secret for app `4286302e-5500-4337-9bb4-5c19d463bcb4`
   - `azure-fabric-db-password` → QA Fabric SQL password

3. **SecretProviderClass in helios-gitops**:
   - Points to the QA Key Vault name
   - Maps secrets to the Kubernetes Secret `iam-service-secrets`

4. **Deployment manifest in helios-gitops**:
   - References the SecretProviderClass
   - Injects secrets as environment variables

---

## 🎯 Why QA is Failing

QA is failing because **one of these is missing**:

1. ❌ No dedicated Key Vault (`kv-helios-qa-iam-XXXXXX` doesn't exist)
2. ❌ No secrets in the backend vault (`helios-qa-backend-kv` might not have IAM secrets)
3. ❌ SecretProviderClass might not exist or points to wrong vault
4. ❌ Secrets might have wrong names

---

## 📋 Next Steps

Check the `helios-gitops` repository:

```bash
# Look for the QA SecretProviderClass
cat apps/qa/iam-service/secret-provider-class.yaml

# Or check the deployment
cat apps/qa/iam-service/deployment.yaml
```

This will tell you:
- What Key Vault QA is configured to use
- What secret names it's trying to fetch
- Whether the configuration exists at all

---

## 📝 Summary

**Key Vault Name:** Configured in `helios-gitops`, not in IAM code  
**Does it matter?** No, as long as SecretProviderClass points to it  
**What matters:** Secrets exist with correct names, RBAC is set up  
**IAM code sees:** Only environment variables, never Key Vault details  
**QA problem:** Missing secrets or missing SecretProviderClass configuration


# GitOps Client ID Configuration - Complete Reference

## ✅ Confirmed: Client ID Configuration Locations

The `AZURE_AD_CLIENT_ID` is configured in the **helios-gitops** repository using Kustomize overlays.

---

## 📁 File Locations in GitHub

### DEV Environment
**File**: `apps/iam-service/base/kustomization.yaml`
**GitHub URL**: https://github.com/qcells-hqct/helios-gitops/blob/main/apps/iam-service/base/kustomization.yaml

**Configuration**:
```yaml
configMapGenerator:
  - name: iam-service-config
    namespace: iam-system
    literals:
      - AZURE_AD_CLIENT_ID=bca3e3f4-473a-49da-9631-6e7b3aba7b4a  # ✅ DEV
      - AZURE_AD_TENANT_ID=f31dc09f-b3a3-4fe5-92bd-f91499994fc4
      - AZURE_AD_ISSUER_URI=https://f31dc09f-b3a3-4fe5-92bd-f91499994fc4.ciamlogin.com/f31dc09f-b3a3-4fe5-92bd-f91499994fc4/v2.0
      - AZURE_AD_AUDIENCE=bca3e3f4-473a-49da-9631-6e7b3aba7b4a,e44b5f7d-eab4-442f-869b-8628d76992ee
```

### QA Environment
**File**: `apps/iam-service/overlays/qa/kustomization.yaml`
**GitHub URL**: https://github.com/qcells-hqct/helios-gitops/blob/main/apps/iam-service/overlays/qa/kustomization.yaml

**Configuration**:
```yaml
configMapGenerator:
  - name: iam-service-config
    namespace: iam-system
    behavior: replace  # This OVERRIDES the base config
    literals:
      - AZURE_AD_CLIENT_ID=4286302e-5500-4337-9bb4-5c19d463bcb4  # ✅ QA
      - AZURE_AD_TENANT_ID=dcd356af-9301-4c90-9ff9-0efe9f0d6d07
      - AZURE_AD_ISSUER_URI=https://dcd356af-9301-4c90-9ff9-0efe9f0d6d07.ciamlogin.com/dcd356af-9301-4c90-9ff9-0efe9f0d6d07/v2.0
      - AZURE_AD_AUDIENCE=4286302e-5500-4337-9bb4-5c19d463bcb4
```

---

## 🎯 Summary Table

| Environment | File Path | Client ID | Tenant ID |
|-------------|-----------|-----------|-----------|
| **DEV** | `apps/iam-service/base/kustomization.yaml` | `bca3e3f4-473a-49da-9631-6e7b3aba7b4a` | `f31dc09f-b3a3-4fe5-92bd-f91499994fc4` |
| **QA** | `apps/iam-service/overlays/qa/kustomization.yaml` | `4286302e-5500-4337-9bb4-5c19d463bcb4` | `dcd356af-9301-4c90-9ff9-0efe9f0d6d07` |

---

## 🔍 How Kustomize Works

### DEV Overlay Structure
```
apps/iam-service/
├── base/
│   └── kustomization.yaml         ← DEV config defined here
└── overlays/
    ├── dev/
    │   └── kustomization.yaml     ← Only references base (no config override)
    ├── qa/
    │   └── kustomization.yaml     ← REPLACES base config with QA values
    └── prod/
        └── kustomization.yaml     ← Would replace with PROD values
```

### DEV Uses Base Config
The DEV overlay (`apps/iam-service/overlays/dev/kustomization.yaml`) is minimal:

```yaml
apiVersion: kustomize.config.k8s.io/v1beta1
kind: Kustomization
resources:
  - ../../base  # Just references base, doesn't override config
images:
  - name: iam-service
    newTag: sha-72a35aa  # Only changes image tag
```

**Result**: DEV uses the config from `base/kustomization.yaml`

### QA Overrides Base Config
The QA overlay (`apps/iam-service/overlays/qa/kustomization.yaml`) replaces the entire ConfigMap:

```yaml
apiVersion: kustomize.config.k8s.io/v1beta1
kind: Kustomization
configMapGenerator:
  - name: iam-service-config
    behavior: replace  # ← KEY: This replaces the base config
    literals:
      - AZURE_AD_CLIENT_ID=4286302e-5500-4337-9bb4-5c19d463bcb4  # QA value
```

**Result**: QA uses its own config, ignoring the base values

---

## ✅ Verification: Both Environments Are Correct

| Environment | Expected Client ID | Configured Client ID | Status |
|-------------|-------------------|---------------------|---------|
| **DEV** | `bca3e3f4-473a-49da-9631-6e7b3aba7b4a` | `bca3e3f4-473a-49da-9631-6e7b3aba7b4a` | ✅ **CORRECT** |
| **QA** | `4286302e-5500-4337-9bb4-5c19d463bcb4` | `4286302e-5500-4337-9bb4-5c19d463bcb4` | ✅ **CORRECT** |

---

## 🔧 Extension Attribute Names Generated

### DEV
```
Client ID: bca3e3f4-473a-49da-9631-6e7b3aba7b4a
Extension Attribute: extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId
```

### QA
```
Client ID: 4286302e-5500-4337-9bb4-5c19d463bcb4
Extension Attribute: extension_4286302e550043379bb45c19d463bcb4_customerId
```

---

## 📋 How to Update Configuration

### To Update DEV:
Edit `apps/iam-service/base/kustomization.yaml` line ~8:
```yaml
- AZURE_AD_CLIENT_ID=bca3e3f4-473a-49da-9631-6e7b3aba7b4a  # Change this line
```

### To Update QA:
Edit `apps/iam-service/overlays/qa/kustomization.yaml` line ~70:
```yaml
- AZURE_AD_CLIENT_ID=4286302e-5500-4337-9bb4-5c19d463bcb4  # Change this line
```

---

## 🎯 Conclusion

✅ **Both DEV and QA are configured correctly with their respective client IDs**  
✅ **Extension attributes will be created with the correct names in each environment**  
✅ **No changes needed - the configuration is already correct!**

If you were seeing issues with extension attributes, it might be due to:
1. **Pods not restarted** after a config change
2. **ArgoCD not synced** the latest GitOps configuration
3. **Old users** created before the correct config was deployed

To verify the current running config in a cluster:
```bash
kubectl get configmap iam-service-config -n iam-system-qa -o yaml | grep AZURE_AD_CLIENT_ID
```


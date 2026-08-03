# Guide: Create Service Principal for Resource Hierarchy Management

This guide shows you how to create a service principal with the minimum permissions needed to create and manage resource hierarchy (organizations, sites, regions, devices).

## 📋 **What You Need**

To create hierarchy using the IAM API, the service principal needs:

### **Required Permission:**
- `iam.resource.create` - To create resources in the hierarchy

### **Recommended Additional Permissions:**
- `iam.resource.read` - To read and query the hierarchy
- `iam.resource.update` - To update resource details
- `iam.resource.delete` - To delete resources

### **Role to Assign:**
Use the `iam-resource-admin` role we just created, which includes all 4 permissions above.

---

## 🚀 **Step-by-Step: Create the Service Principal**

### **Step 1: Navigate to helios-infra CLI directory**
```bash
cd /Users/alokpandey/helios-infra/helios-admin-cli
```

### **Step 2: Create the Service Principal**

#### **For DEV Environment:**
```bash
poetry run helios-admin-cli sp create \
  --name "hierarchy-admin-sp" \
  --description "Service principal for resource hierarchy management" \
  --scope system \
  --role "iam-resource-admin" \
  --non-interactive
```

#### **For QA Environment:**
First, set QA environment variables:
```bash
export AZURE_TENANT_ID="dcd356af-9301-4c90-9ff9-0efe9f0d6d07"
export IAM_API_CLIENT_ID="4286302e-5500-4337-9bb4-5c19d463bcb4"
export HELIOS_IAM_URL="https://helios-qa-apim.azure-api.net/iam/v1"
export AZURE_CLIENT_ID="<your-qa-admin-sp-client-id>"
export AZURE_CLIENT_SECRET="<your-qa-admin-sp-secret>"
```

Then create the SP:
```bash
poetry run helios-admin-cli sp create \
  --name "hierarchy-admin-sp-qa" \
  --description "Service principal for resource hierarchy management in QA" \
  --scope system \
  --role "iam-resource-admin" \
  --non-interactive
```

---

## 📝 **What This Does**

1. **Creates Azure AD App Registration** with:
   - Name: `hierarchy-admin-sp` (or `hierarchy-admin-sp-qa`)
   - Type: Application (service principal)
   - Generates client secret (valid for 2 years)

2. **Registers in IAM Database** with:
   - Scope: `system` (works across all tenants)
   - Active status
   - Audit trail

3. **Assigns Role**: `iam-resource-admin` which includes:
   - ✅ `iam.resource.create:ORGANIZATION`
   - ✅ `iam.resource.read:ORGANIZATION`
   - ✅ `iam.resource.update:ORGANIZATION`
   - ✅ `iam.resource.delete:ORGANIZATION`

4. **Returns Credentials**:
   - Client ID
   - Client Secret (⚠️ save this immediately!)
   - Object ID
   - Tenant ID

---

## 🔑 **Save the Credentials**

The CLI will output something like:
```
============================================================
Service Principal Created Successfully!
============================================================

App ID (Client ID):     a1b2c3d4-e5f6-7890-abcd-ef1234567890
Object ID:              1a2b3c4d-5e6f-7890-1234-567890abcdef
Tenant ID:              f31dc09f-b3a3-4fe5-92bd-f91499994fc4
Client Secret:          AbC8Q~xYz... (copy now - won't show again)
Secret Expires:         2028-07-09

Assigned Roles:
  - iam-resource-admin
```

**⚠️ IMPORTANT**: Save the client secret immediately - it won't be shown again!

---

## ✅ **Test the Service Principal**

### **Step 1: Get an Access Token**
```bash
TENANT_ID="f31dc09f-b3a3-4fe5-92bd-f91499994fc4"
CLIENT_ID="<your-new-sp-client-id>"
CLIENT_SECRET="<your-new-sp-client-secret>"
IAM_API_ID="bca3e3f4-473a-49da-9631-6e7b3aba7b4a"

TOKEN=$(curl -s -X POST "https://login.microsoftonline.com/${TENANT_ID}/oauth2/v2.0/token" \
  -d "client_id=${CLIENT_ID}" \
  -d "client_secret=${CLIENT_SECRET}" \
  -d "scope=api://${IAM_API_ID}/.default" \
  -d "grant_type=client_credentials" | jq -r '.access_token')

echo "Token obtained: ${TOKEN:0:50}..."
```

### **Step 2: Create a Test Organization**
```bash
TENANT_ID="<your-tenant-id>"  # Get from your IAM database

curl -X POST "https://helios-dev-apim.azure-api.net/iam/v1/resource-hierarchy?tenantId=${TENANT_ID}" \
  -H "Authorization: Bearer ${TOKEN}" \
  -H "Content-Type: application/json" \
  -d '{
    "resourceType": "ORGANIZATION",
    "resourceName": "Test Organization",
    "description": "Test organization created via API"
  }'
```

If successful, you'll see:
```json
{
  "resourceId": "...",
  "resourceType": "ORGANIZATION",
  "resourceName": "Test Organization",
  "description": "Test organization created via API",
  "isActive": true
}
```

---

## 📊 **Summary**

| What | Value |
|------|-------|
| **SP Name** | `hierarchy-admin-sp` |
| **SP Scope** | `system` (global) |
| **Role** | `iam-resource-admin` |
| **Permissions** | Create, Read, Update, Delete resources |
| **Use Case** | Create and manage org hierarchy |

The service principal is now ready to create resource hierarchy! 🎉


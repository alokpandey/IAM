# QA Database Connection Guide

## 🎯 Summary

The IAM service in QA uses **Microsoft Fabric SQL** database (not traditional Azure SQL).

## 📋 What We Found

- **Fabric Capacity Name**: `qcellsapifabriccapacityqa`
- **Resource Group**: `resi-qa-us-west-rg`
- **Subscription**: `Hanwha Qcells CES QA` (a09fbdce-96af-4182-b458-855fc3da36c9)
- **Location**: West US
- **Database Name**: `HeliosIAM` (confirmed from app config)

## 🔑 Current Fabric Admins

You are NOT currently in the Fabric capacity admin list. Current admins:
- sudhir.mekala@qcellsces.onmicrosoft.com
- sanjeev.lakkaraju@qcellsces.onmicrosoft.com
- james.avery@qcellsces.onmicrosoft.com
- susmitha.pasupuleti@qcellsces.onmicrosoft.com
- kyungmin.k@qcellsces.onmicrosoft.com
- cris.wagner@qcellsces.onmicrosoft.com
- ashok.bhaskar@qcellsces.onmicrosoft.com

## 🚀 How to Connect to Fabric SQL Database

### Option 1: Get Added as Fabric Admin (Recommended)

**Ask one of the Fabric admins above to:**
1. Go to Fabric Admin Portal (https://app.fabric.microsoft.com)
2. Navigate to Admin Portal → Capacity settings
3. Select `qcellsapifabriccapacityqa`
4. Add `alok.pandey@qcellsces.onmicrosoft.com` to the admin members

### Option 2: Get Workspace Access

The database exists within a Fabric workspace. Ask an admin to:
1. Find the workspace containing `HeliosIAM` database
2. Grant you **Admin** or **Member** role in that workspace

### Option 3: Connect via Fabric Portal

1. Go to https://app.fabric.microsoft.com
2. Sign in with your account (`alok.pandey@qcellsces.onmicrosoft.com`)
3. Navigate to **Data** → **SQL analytics endpoints**
4. Look for `HeliosIAM` or IAM-related databases
5. Get the connection string from there

## 🔌 Expected Connection Details

Based on the IAM service configuration and Microsoft Fabric structure:

**For Azure Data Studio / SQL Server Management Studio:**

```
Server: <fabric-workspace-sql-endpoint>.datawarehouse.fabric.microsoft.com
Database: HeliosIAM
Authentication: Azure Active Directory - Universal with MFA
Account: alok.pandey@qcellsces.onmicrosoft.com
Encrypt: Mandatory
```

**The exact SQL endpoint URL needs to be obtained from:**
- Fabric Portal (app.fabric.microsoft.com)
- Or from one of the Fabric admins
- Or from the IAM service Kubernetes secrets

## 📝 Next Steps

### Immediate Action Required

**Contact one of the Fabric admins** and ask:

> "Hi, I need access to the HeliosIAM database in the QA Fabric capacity (qcellsapifabriccapacityqa) to register a service principal for testing. Can you either:
> 1. Add me (alok.pandey@qcellsces.onmicrosoft.com) as a Fabric capacity admin, or
> 2. Grant me access to the workspace containing the HeliosIAM database, or
> 3. Provide me with the SQL endpoint connection string for the HeliosIAM database?
>
> I need to run the SQL script in `register-sp-qa.sql` to enable the IAM API service principal to create resource hierarchies."

### Alternative: Check Kubernetes Secrets

If you have kubectl access to the QA cluster:

```bash
# Connect to QA cluster
kubectl config use-context <qa-cluster-context>

# Get IAM service secrets
kubectl get secret iam-service-secrets -n helios-qa -o jsonpath='{.data.AZURE_SQL_CONNECTION_STRING}' | base64 -d

# Or describe the pod to see environment variables
kubectl get pods -n helios-qa | grep iam
kubectl describe pod <iam-pod-name> -n helios-qa | grep -A 20 "Environment:"
```

## 🗂️ Files Ready for Database Work

Once you get access, you have these SQL scripts ready:

1. **`register-sp-qa.sql`** - Registers the IAM API service principal and assigns the `iam-admin` role
2. **`qcell-admin-cli/bootstrap-iam-admin-role-dev.sql`** - Creates the `iam-admin` role (if it doesn't exist in QA)

## 📞 Who to Contact

**Recommended contacts** (based on Fabric admin list):
- **Sudhir Mekala** (sudhir.mekala@qcellsces.onmicrosoft.com)
- **Sanjeev Lakkaraju** (sanjeev.lakkaraju@qcellsces.onmicrosoft.com)
- **James Avery** (james.avery@qcellsces.onmicrosoft.com)

## ✅ Once You Have Access

1. Connect to the database using Azure Data Studio
2. Run this to verify connection:
   ```sql
   SELECT @@VERSION;
   SELECT DB_NAME();
   ```
3. Check if `iam-admin` role exists:
   ```sql
   SELECT RoleId, RoleName FROM security.Roles WHERE RoleName = 'iam-admin';
   ```
4. Run `register-sp-qa.sql`
5. Run `create-hierarchy-qa.sh` again

---

**Summary**: The database exists in Microsoft Fabric, not traditional SQL. You need workspace access from one of the Fabric admins to connect and run SQL scripts.


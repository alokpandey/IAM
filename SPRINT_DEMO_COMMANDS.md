# Sprint Demo: Group-Based RBAC - Quick Reference

## Prerequisites
```bash
# Set environment variables
export BASE_URL="http://localhost:8080/api"
export PRIME_TENANT_ID="c50e00b9-41aa-4c56-8f61-9b0061617fe3"
export PRIME_ORG_ID="4c93629b-2323-46c2-abd1-53942129ed10"
export ALOK_USER_ID="a49d6f2d-a461-4ab6-b55c-e5ce703e165a"
export EXEC_GROUP_ID="aae3711c-d83e-4422-a62d-a3d430d379a9"
export EXEC_ROLE_ID="f7c59f99-37e6-42f3-8a3d-b2c5e4d87bda"

# Get access token
export TOKEN=$(curl -s -X POST "https://login.microsoftonline.com/f31dc09f-b3a3-4fe5-92bd-f91499994fc4/oauth2/v2.0/token" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "client_id=bca3e3f4-473a-49da-9631-6e7b3aba7b4a&client_secret=${SECRET_REDACTED}&scope=api://bca3e3f4-473a-49da-9631-6e7b3aba7b4a/.default&grant_type=client_credentials" \
  | jq -r '.access_token')
```

---

## 1️⃣ CREATE GROUP

**Command:**
```bash
curl -X POST "${BASE_URL}/groups?tenantId=${PRIME_TENANT_ID}" \
  -H "Authorization: Bearer ${TOKEN}" \
  -H "Content-Type: application/json" \
  -d '{"groupName":"DevOps Team","description":"DevOps engineers group"}' | jq '.'
```

**What it does:** Creates a new user group for organizing users and assigning permissions

---

## 2️⃣ ADD USER TO GROUP

**Command:**
```bash
curl -X POST "${BASE_URL}/groups/${EXEC_GROUP_ID}/members?tenantId=${PRIME_TENANT_ID}" \
  -H "Authorization: Bearer ${TOKEN}" \
  -H "Content-Type: application/json" \
  -d "{\"userId\":\"${ALOK_USER_ID}\"}" | jq '.'
```

**What it does:** Adds Alok to the Executives group as a member

---

## 3️⃣ ASSIGN ROLE TO GROUP

**Command:**
```bash
curl -X POST "${BASE_URL}/groups/${EXEC_GROUP_ID}/roles?tenantId=${PRIME_TENANT_ID}" \
  -H "Authorization: Bearer ${TOKEN}" \
  -H "Content-Type: application/json" \
  -d "{\"roleId\":\"${EXEC_ROLE_ID}\",\"resourceId\":\"${PRIME_ORG_ID}\"}" | jq '.'
```

**What it does:** Assigns the Executive role to the group at the Organization scope. All group members now inherit this role.

---

## 4️⃣ CHECK ACCESS (Permission Granted via Group)

**Command:**
```bash
curl -X POST "${BASE_URL}/authorize/check?tenantId=${PRIME_TENANT_ID}" \
  -H "Authorization: Bearer ${TOKEN}" \
  -H "Content-Type: application/json" \
  -d "{\"userId\":\"${ALOK_USER_ID}\",\"resourceId\":\"${PRIME_ORG_ID}\",\"action\":\"helios.device.read\"}" | jq '.'
```

**Expected result:** `"allowed": true` ✅ - User inherits permission from group membership!

---

## 5️⃣ REMOVE USER FROM GROUP

**Command:**
```bash
curl -X DELETE "${BASE_URL}/groups/${EXEC_GROUP_ID}/members/${ALOK_USER_ID}?tenantId=${PRIME_TENANT_ID}" \
  -H "Authorization: Bearer ${TOKEN}" -w "\nHTTP Status: %{http_code}\n"
```

**What it does:** Removes Alok from the Executives group (soft delete)

---

## 6️⃣ CHECK ACCESS AGAIN (Permission Revoked)

**Command:**
```bash
curl -X POST "${BASE_URL}/authorize/check?tenantId=${PRIME_TENANT_ID}" \
  -H "Authorization: Bearer ${TOKEN}" \
  -H "Content-Type: application/json" \
  -d "{\"userId\":\"${ALOK_USER_ID}\",\"resourceId\":\"${PRIME_ORG_ID}\",\"action\":\"helios.device.read\"}" | jq '.'
```

**Expected result:** `"allowed": false` ❌ - Permission automatically revoked when removed from group!

---

## Summary

**Group-Based RBAC Features:**
- ✅ Users inherit permissions from group memberships
- ✅ Role assignments apply to all group members
- ✅ Dynamic permission changes (add/remove users affects their permissions immediately)
- ✅ Simplified permission management (assign once to group vs. individually to each user)
- ✅ Soft-delete with restoration support
- ✅ Tenant isolation enforced

**Demo Flow:**
1. Create group → 2. Add user → 3. Assign role to group → 4. User has permission ✅
5. Remove user → 6. User loses permission ✅


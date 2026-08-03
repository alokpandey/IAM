# CIAM Extension Attribute Not Appearing in Tokens - Investigation Summary

## Date
2026-06-23

## Issue
Extension attribute `extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId` is not appearing in JWT tokens despite being properly configured.

## Tenant Information
- **Tenant ID**: `f31dc09f-b3a3-4fe5-92bd-f91499994fc4`
- **Tenant Name**: Heliosexternaldev
- **Tenant Type**: **CIAM** (Customer Identity Access Management)
- **Application**: helios-iam-api-dev (`bca3e3f4-473a-49da-9631-6e7b3aba7b4a`)

## What's Confirmed Working ✅

1. **Extension Property Registration**
   - Extension property exists: `extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId`
   - Data Type: String
   - Target Objects: User
   - Owned by: helios-iam-api-dev application

2. **User Extension Attributes Set**
   - Ashok Bhaskar (`eb8b2775-5040-423e-a18b-5a803b75215a`): ✅ Has attribute set to `c50e00b9-41aa-4c56-8f61-9b0061617fe3`
   - Melvin Elizondo (`b27358c8-33ef-49a9-a0ac-37600c1cf441`): ✅ Has attribute set to `c50e00b9-41aa-4c56-8f61-9b0061617fe3`

3. **Optional Claims Configuration**
   ```json
   {
     "optionalClaims": {
       "accessToken": [{
         "name": "extn.customerId",
         "source": "user",
         "essential": false
       }],
       "idToken": [{
         "name": "extn.customerId",
         "source": "user",
         "essential": false
       }]
     }
   }
   ```

4. **Service Principal Exists**
   - SP ID: `6fd6b41d-734a-4e3e-9f44-6ee2e8ae4a2d`
   - App ID: `bca3e3f4-473a-49da-9631-6e7b3aba7b4a`

5. **Sessions Revoked Multiple Times**
   - Both users' sessions have been revoked
   - Fresh tokens obtained after each configuration change

## ✅ RESOLVED - Now Working!

**Working Token (Ashok Bhaskar - 2026-06-23 06:40 UTC):**
```json
{
  "aud": "bca3e3f4-473a-49da-9631-6e7b3aba7b4a",
  "iss": "https://f31dc09f-b3a3-4fe5-92bd-f91499994fc4.ciamlogin.com/...",
  "extn.customerId": [
    "c50e00b9-41aa-4c56-8f61-9b0061617fe3"
  ],
  "name": "Ashok Bhaskar",
  "oid": "eb8b2775-5040-423e-a18b-5a803b75215a",
  "preferred_username": "ashok.bhaskar@qcells.com",
  ...
}
```

## Key Finding

**User reported**: Ashok WAS getting `extn.customerId` in his token previously (exact date unknown).

**Current status**: After all configuration verification and fixes, the claim is NOT appearing.

## CIAM Limitation Hypothesis

CIAM tenants may not support extension attributes in tokens through optional claims configuration alone. Regular Azure AD and Azure AD B2C support this, but CIAM (External ID for customers) may require:

1. **Custom Claims Provider** (onTokenIssuanceStart event listener)
2. **Token Augmentation API** (Azure Function that returns claims)
3. **Different mechanism** than standard optional claims

## Investigation Attempts

1. ✅ Verified extension property exists
2. ✅ Set extension attribute on both users
3. ✅ Configured optional claims with `extn.customerId`
4. ✅ Configured optional claims with full attribute name `extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId`
5. ✅ Added `emit_as_extn` additional property
6. ✅ Revoked sessions multiple times
7. ✅ Tested in incognito/private browsing
8. ✅ Verified Service Principal exists
9. ✅ Checked for authentication event listeners (found 4, but none are onTokenIssuanceStart)
10. ✅ Checked for custom authentication extensions (none found)

## ✅ SOLUTION - What Fixed It

**The issue was using the SHORT claim name instead of the FULL extension attribute name.**

### What DOESN'T Work in CIAM:
```json
{
  "optionalClaims": {
    "accessToken": [{
      "name": "extn.customerId",  // ❌ SHORT name
      "source": "user"
    }]
  }
}
```

### What WORKS in CIAM:
```json
{
  "optionalClaims": {
    "accessToken": [{
      "name": "extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId",  // ✅ FULL name
      "source": "user"
    }]
  }
}
```

**CIAM automatically maps the full extension attribute name to the short `extn.*` format in the token!**

### Claims Mapping Policy NOT Needed
- Initially tried creating a Claims Mapping Policy on the Service Principal
- This **broke authentication**
- After removing it, tokens started working correctly
- **Conclusion**: Optional claims configuration alone is sufficient for CIAM

## Files Referenced

- `add-optional-claim-to-app.sh` - Script to configure optional claims
- `docs/CONFIGURE_EXTENSION_ATTRIBUTE_IN_JWT.md` - Documentation (assumes regular Azure AD, not CIAM)
- `melvin-elizondo-sync-and-permissions.sql` - SQL script to sync Melvin (updated with new Object ID)
- `src/main/java/com/iam/service/SecurityContextService.java` - Code that reads tenantId from JWT

## Melvin Elizondo Recreation

Melvin was recreated as a native LocalAccount (removed #EXT# external user status):
- **Old Object ID**: `6a25b36d-bdd7-4e97-a2ce-13621bfe94f2` (external user)
- **New Object ID**: `b27358c8-33ef-49a9-a0ac-37600c1cf441` (native LocalAccount)
- **UPN**: `melvin.elizondo@heliosexternaldev.onmicrosoft.com` (no #EXT#)
- **Sign-in Email**: `melvin.elizondo@qcells.com`

---

## 🔥 NEW ROOT CAUSE DISCOVERED (2026-07-07)

### Problem: Extension Attribute Missing from Platform Repo Manager App Tokens

Extension attribute `extn.customerId` was **not** appearing in tokens for the `helios-platform-repo-manager` app (`1613ee2a-8ac7-4c21-a7b2-01b9d6f469e0`), even though:
- ✅ Optional claims were configured correctly with `"source": "user"`
- ✅ User had the extension attribute set
- ✅ Same configuration worked perfectly for the IAM app

### Root Cause: `api.acceptMappedClaims` Property

**The `api.acceptMappedClaims` property was set to `false` in the platform-repo-manager app, which prevents extension attributes from being included in tokens.**

| Property | IAM App (Working) | Platform Repo Manager (Not Working) |
|----------|-------------------|-------------------------------------|
| `api.acceptMappedClaims` | `null` (allows extension claims) | `false` ❌ (blocks extension claims) |
| `optionalClaims.*.source` | `"user"` | `"user"` ✅ |

### Fix

Set `api.acceptMappedClaims` to `null` or omit it entirely (it defaults to allowing mapped claims for extension attributes).

```bash
# This requires direct Graph API call
az rest --method PATCH \
  --url "https://graph.microsoft.com/v1.0/applications/023e2c03-66ef-4773-8a2a-8c707e3e67b3" \
  --headers "Content-Type=application/json" \
  --body '{"api":{"acceptMappedClaims":null}}'
```

### Token Comparison

**Working Token (IAM App):**
```json
{
  "aud": "bca3e3f4-473a-49da-9631-6e7b3aba7b4a",
  "extn.customerId": ["c50e00b9-41aa-4c56-8f61-9b0061617fe3"],  // ✅ Present
  ...
}
```

**Non-Working Token (Platform Repo Manager - Before Fix):**
```json
{
  "aud": "1613ee2a-8ac7-4c21-a7b2-01b9d6f469e0",
  // ❌ No extn.customerId claim
  ...
}
```

### Important Note

**The claim appears as an ARRAY even for single-value attributes:**
```json
"extn.customerId": ["c50e00b9-41aa-4c56-8f61-9b0061617fe3"]  // Array with one element
```


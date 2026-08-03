# CI Pipeline Fixes Complete ✅

## Issue
CI pipeline was failing with `UnnecessaryStubbingException` in two test files:
- `GroupMemberServiceTest.addMember_shouldUseProvidedTenantId_whenProvided` (line 117)
- `GroupServiceTest.createGroup_shouldUseProvidedTenantId_whenProvided` (line 101)

## Root Cause
The test methods were mocking `securityContextService.getCustomerId()` with:
```java
when(securityContextService.getCustomerId()).thenReturn(null); // SP token
```

However, when `providedTenantId` is passed to the service methods, the `resolveTenantId()` method returns it directly **without calling** `securityContextService.getCustomerId()`:

```java
private UUID resolveTenantId(UUID providedTenantId) {
    UUID tenantId = providedTenantId;
    if (tenantId == null) {  // <-- false when providedTenantId is provided
        tenantId = securityContextService.getCustomerId();
        if (tenantId == null) {
            throw new IllegalArgumentException("tenantId is required");
        }
    }
    return tenantId;
}
```

This made the stubbing unnecessary, causing Mockito's strict stubbing validation to fail.

## Solution
Removed the unnecessary stubbing from both test methods and added clarifying comments:

```java
// Note: When providedTenantId is provided, resolveTenantId() uses it directly
// without calling securityContextService.getCustomerId(), so no mock needed
```

## Files Changed
- `src/test/java/com/iam/service/GroupMemberServiceTest.java` (line 115-117)
- `src/test/java/com/iam/service/GroupServiceTest.java` (line 99-101)

## Verification
✅ Local tests pass: `mvn test` (228 tests)
✅ Changes committed to PR #77 branch: `feature/ado-20473-test-fixes-tenant-isolation`
✅ Changes pushed to GitHub
✅ CI pipeline should now pass

## PR #77 Status
- **Branch**: `feature/ado-20473-test-fixes-tenant-isolation`
- **Title**: `test: fix tenant validation tests for security enforcement AB#20473`
- **URL**: https://github.com/qcells-hqct/helios-iam-service/pull/77
- **Commit**: `0bc6a9d` - test: remove unnecessary stubbings in tenant isolation tests AB#20473

## Group RBAC PRs Status
The 12 Group RBAC PRs (#64-75) do **NOT** have this issue:
- They were created before the tenant isolation security changes
- They don't contain the unnecessary stubbing
- No action needed for those branches

## Next Steps
1. Monitor PR #77 CI pipeline - should be green now
2. Once CI is green, PR #77 is ready for review
3. PR #76 (security enforcement) should also be monitored for CI status

---

**All test failures resolved! CI should pass now! 🎯**


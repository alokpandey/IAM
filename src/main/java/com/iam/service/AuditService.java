package com.iam.service;

import com.iam.entity.AuditLog;
import com.iam.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * qcell
 * audit service for logging all important actions
 *
 * TRANSACTION PROPAGATION: Uses REQUIRED (not REQUIRES_NEW) to avoid transaction suspension deadlock.
 * This means audit logs participate in the parent transaction and will roll back if the parent fails.
 * Audit logs are saved only when the entire operation succeeds.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    /**
     * log user creation
     * Note: Changed from REQUIRES_NEW to REQUIRED to avoid transaction suspension deadlock
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void logUserCreation(UUID tenantId, UUID userId, String performedBy, String message) {
        log.debug("Logging user creation audit for user {} in tenant {}", userId, tenantId);

        AuditLog auditLog = AuditLog.builder()
                .tenantId(tenantId)
                .actorUserId(userId)
                .actorEmail(performedBy)
                .eventType("USER_CREATE")
                .targetResourceType("USER")
                .targetResourceId(userId.toString())
                .oldValues(message)
                .correlationId(MDC.get("correlationId"))
                .resultStatus("SUCCESS")
                .createdBy(performedBy)
                .updatedBy(performedBy)
                .build();

        auditLogRepository.save(auditLog);
    }

    /**
     * log user update
     * Note: Changed from REQUIRES_NEW to REQUIRED to avoid transaction suspension deadlock
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void logUserUpdate(UUID tenantId, UUID userId, String performedBy, String message) {
        log.debug("Logging user update audit for user {} in tenant {}", userId, tenantId);

        AuditLog auditLog = AuditLog.builder()
                .tenantId(tenantId)
                .actorUserId(userId)
                .actorEmail(performedBy)
                .eventType("USER_UPDATE")
                .targetResourceType("USER")
                .targetResourceId(userId.toString())
                .oldValues(message)
                .correlationId(MDC.get("correlationId"))
                .resultStatus("SUCCESS")
                .createdBy(performedBy)
                .updatedBy(performedBy)
                .build();

        auditLogRepository.save(auditLog);
    }

    /**
     * log user deletion
     * Note: Changed from REQUIRES_NEW to REQUIRED to avoid transaction suspension deadlock
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void logUserDeletion(UUID tenantId, UUID userId, String performedBy, String message) {
        log.debug("Logging user deletion audit for user {} in tenant {}", userId, tenantId);

        AuditLog auditLog = AuditLog.builder()
                .tenantId(tenantId)
                .actorUserId(userId)
                .actorEmail(performedBy)
                .eventType("USER_DELETE")
                .targetResourceType("USER")
                .targetResourceId(userId.toString())
                .oldValues(message)
                .correlationId(MDC.get("correlationId"))
                .resultStatus("SUCCESS")
                .createdBy(performedBy)
                .updatedBy(performedBy)
                .build();

        auditLogRepository.save(auditLog);
    }

    /**
     * log user sync with azure ad
     * Note: Changed from REQUIRES_NEW to REQUIRED to avoid transaction suspension deadlock
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void logUserSync(UUID tenantId, UUID userId, String performedBy, String message, boolean success) {
        log.debug("Logging user sync audit for user {} in tenant {}: {}", userId, tenantId, success ? "SUCCESS" : "FAILURE");

        AuditLog auditLog = AuditLog.builder()
                .tenantId(tenantId)
                .actorUserId(userId)
                .actorEmail(performedBy)
                .eventType("USER_SYNC")
                .targetResourceType("USER")
                .targetResourceId(userId.toString())
                .oldValues(message)
                .correlationId(MDC.get("correlationId"))
                .resultStatus(success ? "SUCCESS" : "FAILURE")
                .errorMessage(success ? null : message)
                .createdBy(performedBy)
                .updatedBy(performedBy)
                .build();

        auditLogRepository.save(auditLog);
    }

    /**
     * log generic action
     * Note: Changed from REQUIRES_NEW to REQUIRED to avoid transaction suspension deadlock
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void logAction(UUID tenantId, UUID userId, String action, String entityType,
                          String entityId, String changes, boolean success) {
        log.debug("Logging audit: action={}, entityType={}, entityId={}, success={}",
                  action, entityType, entityId, success);

        AuditLog auditLog = AuditLog.builder()
                .tenantId(tenantId)
                .actorUserId(userId)
                .eventType(action)
                .targetResourceType(entityType)
                .targetResourceId(entityId)
                .oldValues(changes)
                .correlationId(MDC.get("correlationId"))
                .resultStatus(success ? "SUCCESS" : "FAILURE")
                .errorMessage(success ? null : changes)
                .createdBy("system")
                .updatedBy("system")
                .build();

        auditLogRepository.save(auditLog);
    }

    /**
     * log role assignment creation
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void logRoleAssignment(UUID tenantId, UUID userId, UUID roleId, String roleName,
                                  UUID resourceId, String resourceName, String performedBy) {
        log.debug("logging role assignment audit: userId={}, roleId={}, resourceId={}", userId, roleId, resourceId);

        String details = String.format("assigned role '%s' to user at resource '%s'", roleName, resourceName);

        AuditLog auditLog = AuditLog.builder()
                .tenantId(tenantId)
                .actorUserId(userId)
                .actorEmail(performedBy)
                .eventType("ROLE_ASSIGNED")
                .targetResourceType("RoleAssignment")
                .targetResourceId(userId.toString())
                .newValues(details)
                .correlationId(MDC.get("correlationId"))
                .resultStatus("SUCCESS")
                .createdBy(performedBy)
                .updatedBy(performedBy)
                .build();

        auditLogRepository.save(auditLog);
    }

    /**
     * log role assignment removal
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void logRoleUnassignment(UUID tenantId, UUID assignmentId, UUID userId, UUID roleId,
                                    String roleName, UUID resourceId, String resourceName, String performedBy) {
        log.debug("logging role unassignment audit: assignmentId={}, userId={}, roleId={}", assignmentId, userId, roleId);

        String details = String.format("removed role '%s' from user at resource '%s'", roleName, resourceName);

        AuditLog auditLog = AuditLog.builder()
                .tenantId(tenantId)
                .actorUserId(userId)
                .actorEmail(performedBy)
                .eventType("ROLE_UNASSIGNED")
                .targetResourceType("RoleAssignment")
                .targetResourceId(assignmentId.toString())
                .oldValues(details)
                .correlationId(MDC.get("correlationId"))
                .resultStatus("SUCCESS")
                .createdBy(performedBy)
                .updatedBy(performedBy)
                .build();

        auditLogRepository.save(auditLog);
    }

    /**
     * log authorization check
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void logAuthorizationCheck(UUID tenantId, UUID userId, String action, UUID resourceId,
                                      String resourceName, boolean allowed, String reason) {
        log.debug("logging authorization check audit: userId={}, action={}, resourceId={}, allowed={}",
                  userId, action, resourceId, allowed);

        String details = String.format("action='%s' on resource='%s', result=%s, reason='%s'",
                action, resourceName, allowed ? "ALLOWED" : "DENIED", reason);

        AuditLog auditLog = AuditLog.builder()
                .tenantId(tenantId)
                .actorUserId(userId)
                .eventType("AUTHORIZATION_CHECK")
                .targetResourceType("Resource")
                .targetResourceId(resourceId.toString())
                .newValues(details)
                .correlationId(MDC.get("correlationId"))
                .resultStatus(allowed ? "SUCCESS" : "DENIED")
                .createdBy("system")
                .updatedBy("system")
                .build();

        auditLogRepository.save(auditLog);
    }

    /**
     * log authentication event (token issuance)
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void logAuthentication(String principalId, String principalType, String scope,
                                  boolean success, String errorMessage) {
        log.debug("logging authentication audit: principalId={}, principalType={}, success={}",
                  principalId, principalType, success);

        String details = String.format("principalType='%s', scope='%s'", principalType, scope);

        AuditLog auditLog = AuditLog.builder()
                .tenantId(null) // authentication is tenant-agnostic
                .actorEmail(principalId)
                .eventType("AUTHENTICATION")
                .targetResourceType("Token")
                .targetResourceId(principalId)
                .newValues(details)
                .correlationId(MDC.get("correlationId"))
                .resultStatus(success ? "SUCCESS" : "FAILURE")
                .errorMessage(errorMessage)
                .createdBy("system")
                .updatedBy("system")
                .build();

        auditLogRepository.save(auditLog);
    }

    /**
     * log resource hierarchy operation
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void logResourceOperation(UUID tenantId, String operation, UUID resourceId,
                                     String resourceName, String resourceType, String performedBy) {
        log.debug("logging resource operation audit: operation={}, resourceId={}, resourceType={}",
                  operation, resourceId, resourceType);

        String details = String.format("resourceName='%s', resourceType='%s'", resourceName, resourceType);

        AuditLog auditLog = AuditLog.builder()
                .tenantId(tenantId)
                .actorEmail(performedBy)
                .eventType(operation)
                .targetResourceType("Resource")
                .targetResourceId(resourceId.toString())
                .newValues(details)
                .correlationId(MDC.get("correlationId"))
                .resultStatus("SUCCESS")
                .createdBy(performedBy)
                .updatedBy(performedBy)
                .build();

        auditLogRepository.save(auditLog);
    }

    /**
     * log role update
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void logRoleUpdate(UUID tenantId, UUID roleId, String roleName, String changes, String performedBy) {
        log.debug("logging role update audit: roleId={}, roleName={}", roleId, roleName);

        AuditLog auditLog = AuditLog.builder()
                .tenantId(tenantId)
                .actorEmail(performedBy)
                .eventType("ROLE_UPDATED")
                .targetResourceType("Role")
                .targetResourceId(roleId.toString())
                .oldValues(changes)
                .correlationId(MDC.get("correlationId"))
                .resultStatus("SUCCESS")
                .createdBy(performedBy)
                .updatedBy(performedBy)
                .build();

        auditLogRepository.save(auditLog);
    }

    /**
     * log role deletion
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void logRoleDeletion(UUID tenantId, UUID roleId, String roleName, String performedBy) {
        log.debug("logging role deletion audit: roleId={}, roleName={}", roleId, roleName);

        String details = String.format("deleted role '%s'", roleName);

        AuditLog auditLog = AuditLog.builder()
                .tenantId(tenantId)
                .actorEmail(performedBy)
                .eventType("ROLE_DELETED")
                .targetResourceType("Role")
                .targetResourceId(roleId.toString())
                .oldValues(details)
                .correlationId(MDC.get("correlationId"))
                .resultStatus("SUCCESS")
                .createdBy(performedBy)
                .updatedBy(performedBy)
                .build();

        auditLogRepository.save(auditLog);
    }

    /**
     * log group creation
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void logGroupCreation(UUID tenantId, UUID groupId, String performedBy, String message) {
        log.debug("Logging group creation audit for group {} in tenant {}", groupId, tenantId);

        AuditLog auditLog = AuditLog.builder()
                .tenantId(tenantId)
                .actorEmail(performedBy)
                .eventType("GROUP_CREATE")
                .targetResourceType("GROUP")
                .targetResourceId(groupId.toString())
                .oldValues(message)
                .correlationId(MDC.get("correlationId"))
                .resultStatus("SUCCESS")
                .createdBy(performedBy)
                .updatedBy(performedBy)
                .build();

        auditLogRepository.save(auditLog);
    }

    /**
     * log group update
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void logGroupUpdate(UUID tenantId, UUID groupId, String performedBy, String message) {
        log.debug("Logging group update audit for group {} in tenant {}", groupId, tenantId);

        AuditLog auditLog = AuditLog.builder()
                .tenantId(tenantId)
                .actorEmail(performedBy)
                .eventType("GROUP_UPDATE")
                .targetResourceType("GROUP")
                .targetResourceId(groupId.toString())
                .oldValues(message)
                .correlationId(MDC.get("correlationId"))
                .resultStatus("SUCCESS")
                .createdBy(performedBy)
                .updatedBy(performedBy)
                .build();

        auditLogRepository.save(auditLog);
    }

    /**
     * log group deletion
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void logGroupDeletion(UUID tenantId, UUID groupId, String performedBy, String message) {
        log.debug("Logging group deletion audit for group {} in tenant {}", groupId, tenantId);

        AuditLog auditLog = AuditLog.builder()
                .tenantId(tenantId)
                .actorEmail(performedBy)
                .eventType("GROUP_DELETE")
                .targetResourceType("GROUP")
                .targetResourceId(groupId.toString())
                .oldValues(message)
                .correlationId(MDC.get("correlationId"))
                .resultStatus("SUCCESS")
                .createdBy(performedBy)
                .updatedBy(performedBy)
                .build();

        auditLogRepository.save(auditLog);
    }

    /**
     * log group member added
     * captures both group and user UUIDs for queryable audit trail
     * format: targetResourceId = "groupId:userId" enables queries like:
     * - find all groups user X was added to: WHERE targetResourceId LIKE '%:userId'
     * - find all users added to group Y: WHERE targetResourceId LIKE 'groupId:%'
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void logGroupMemberAdded(UUID tenantId, UUID groupId, UUID userId, String performedBy, String message) {
        log.debug("Logging group member added audit for group {} user {} in tenant {}", groupId, userId, tenantId);

        AuditLog auditLog = AuditLog.builder()
                .tenantId(tenantId)
                .actorEmail(performedBy)
                .eventType("GROUP_MEMBER_ADDED")
                .targetResourceType("GroupMembership")
                .targetResourceId(groupId.toString() + ":" + userId.toString())  // composite key for queryability
                .newValues(message)
                .correlationId(MDC.get("correlationId"))
                .resultStatus("SUCCESS")
                .createdBy(performedBy)
                .updatedBy(performedBy)
                .build();

        auditLogRepository.save(auditLog);
    }

    /**
     * log group member removed
     * captures both group and user UUIDs for queryable audit trail
     * format: targetResourceId = "groupId:userId" enables queries like:
     * - find all groups user X was removed from: WHERE targetResourceId LIKE '%:userId'
     * - find all users removed from group Y: WHERE targetResourceId LIKE 'groupId:%'
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void logGroupMemberRemoved(UUID tenantId, UUID groupId, UUID userId, String performedBy, String message) {
        log.debug("Logging group member removed audit for group {} user {} in tenant {}", groupId, userId, tenantId);

        AuditLog auditLog = AuditLog.builder()
                .tenantId(tenantId)
                .actorEmail(performedBy)
                .eventType("GROUP_MEMBER_REMOVED")
                .targetResourceType("GroupMembership")
                .targetResourceId(groupId.toString() + ":" + userId.toString())  // composite key for queryability
                .oldValues(message)
                .correlationId(MDC.get("correlationId"))
                .resultStatus("SUCCESS")
                .createdBy(performedBy)
                .updatedBy(performedBy)
                .build();

        auditLogRepository.save(auditLog);
    }

    /**
     * log group role assignment
     * captures group, role, and resource for queryable audit trail
     * format: targetResourceId = "groupId:roleId:resourceId"
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void logGroupRoleAssignment(UUID tenantId, UUID groupId, String groupName, UUID roleId,
                                       String roleName, UUID resourceId, String resourceName,
                                       String performedBy, String message) {
        log.debug("logging group role assignment audit: groupId={}, roleId={}, resourceId={}", groupId, roleId, resourceId);

        String details = String.format("assigned role '%s' to group '%s' at resource '%s': %s",
                roleName, groupName, resourceName, message);

        AuditLog auditLog = AuditLog.builder()
                .tenantId(tenantId)
                .actorEmail(performedBy)
                .eventType("GROUP_ROLE_ASSIGNED")
                .targetResourceType("GroupRole")
                .targetResourceId(groupId.toString() + ":" + roleId.toString() + ":" + resourceId.toString())
                .newValues(details)
                .correlationId(MDC.get("correlationId"))
                .resultStatus("SUCCESS")
                .createdBy(performedBy)
                .updatedBy(performedBy)
                .build();

        auditLogRepository.save(auditLog);
    }

    /**
     * log group role removal
     * captures group, role, and resource for queryable audit trail
     * format: targetResourceId = "groupId:roleId:resourceId"
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void logGroupRoleRemoval(UUID tenantId, UUID groupId, String groupName, UUID roleId,
                                    String roleName, UUID resourceId, String resourceName,
                                    String performedBy, String message) {
        log.debug("logging group role removal audit: groupId={}, roleId={}, resourceId={}", groupId, roleId, resourceId);

        String details = String.format("removed role '%s' from group '%s' at resource '%s': %s",
                roleName, groupName, resourceName, message);

        AuditLog auditLog = AuditLog.builder()
                .tenantId(tenantId)
                .actorEmail(performedBy)
                .eventType("GROUP_ROLE_REMOVED")
                .targetResourceType("GroupRole")
                .targetResourceId(groupId.toString() + ":" + roleId.toString() + ":" + resourceId.toString())
                .oldValues(details)
                .correlationId(MDC.get("correlationId"))
                .resultStatus("SUCCESS")
                .createdBy(performedBy)
                .updatedBy(performedBy)
                .build();

        auditLogRepository.save(auditLog);
    }
}


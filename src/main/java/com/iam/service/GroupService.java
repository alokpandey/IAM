package com.iam.service;

import com.iam.dto.CreateGroupRequest;
import com.iam.dto.GroupDTO;
import com.iam.dto.UpdateGroupRequest;
import com.iam.entity.Group;
import com.iam.exception.ResourceAlreadyExistsException;
import com.iam.exception.ResourceNotFoundException;
import com.iam.repository.GroupRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * qcell
 * service for group management operations
 * handles group creation, update, retrieval, and soft deletion with tenant isolation
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class GroupService {

    private final GroupRepository groupRepository;
    private final SecurityContextService securityContextService;
    private final AuditService auditService;

    /**
     * resolve tenant id from provided parameter or jwt token
     * SECURITY: Validates caller-supplied tenantId against JWT claim for user tokens
     *
     * @param providedTenantId optional tenant id
     * @return resolved tenant id
     * @throws IllegalArgumentException if tenant id cannot be determined or validation fails
     */
    private UUID resolveTenantId(UUID providedTenantId) {
        // get tenantId from JWT (null for service principals, present for user tokens)
        UUID jwtTenantId = securityContextService.getCustomerId();

        // if no tenantId provided, use JWT tenantId
        if (providedTenantId == null) {
            if (jwtTenantId == null) {
                throw new IllegalArgumentException("tenantId is required (not available in token)");
            }
            return jwtTenantId;
        }

        // if user token has tenantId, validate that provided matches JWT
        if (jwtTenantId != null && !jwtTenantId.equals(providedTenantId)) {
            log.error("Tenant ID mismatch - JWT: {}, Provided: {}", jwtTenantId, providedTenantId);
            throw new SecurityException("tenantId parameter does not match authenticated user's tenant");
        }

        // for service principals (jwtTenantId is null), trust the provided tenantId
        return providedTenantId;
    }

    /**
     * resolve actor email from security context
     *
     * @return user email or "system" if not available
     */
    private String resolveActorEmail() {
        String userEmail = securityContextService.getUserEmail();
        return userEmail != null ? userEmail : "system";
    }

    /**
     * create a new group
     *
     * @param request group creation request
     * @param providedTenantId tenant id (optional - extracted from JWT if not provided)
     * @return created group dto
     */
    @Transactional
    public GroupDTO createGroup(CreateGroupRequest request, UUID providedTenantId) {
        UUID tenantId = resolveTenantId(providedTenantId);
        String userEmail = resolveActorEmail();

        log.info("Creating group: {} for tenant: {} by user: {}", request.getGroupName(), tenantId, userEmail);

        // check if an active group with this name already exists
        if (groupRepository.existsByGroupNameAndTenantId(request.getGroupName(), tenantId)) {
            throw new ResourceAlreadyExistsException("Group already exists: " + request.getGroupName());
        }

        // check if a soft-deleted group with this name exists and restore it
        Optional<Group> deletedGroup = groupRepository.findByGroupNameAndTenantIdIncludingDeleted(request.getGroupName(), tenantId);
        if (deletedGroup.isPresent() && deletedGroup.get().getIsDeleted()) {
            log.info("Restoring soft-deleted group: {} for tenant: {}", request.getGroupName(), tenantId);
            Group group = deletedGroup.get();

            // restore the group
            LocalDateTime now = LocalDateTime.now();
            group.setIsDeleted(false);
            group.setDeletedAtUTC(null);
            group.setDeletedBy(null);
            group.setIsActive(true);
            group.setDescription(request.getDescription()); // update description
            group.setUpdatedAtUTC(now);
            group.setUpdatedBy(userEmail);

            group = groupRepository.save(group);
            log.info("Group restored successfully: {} with id: {}", group.getGroupName(), group.getUserGroupId());

            // audit log for group restoration
            auditService.logGroupCreation(tenantId, group.getUserGroupId(), userEmail,
                    "Group restored from deleted state: " + group.getGroupName());

            return mapToDTO(group);
        }

        // create new group entity
        LocalDateTime now = LocalDateTime.now();
        Group group = Group.builder()
                .tenantId(tenantId)
                .groupName(request.getGroupName())
                .description(request.getDescription())
                .isActive(true)
                .isDeleted(false)
                .createdAtUTC(now)
                .updatedAtUTC(now)
                .createdBy(userEmail)
                .updatedBy(userEmail)
                .build();

        group = groupRepository.save(group);
        log.info("Group created successfully: {} with id: {}", group.getGroupName(), group.getUserGroupId());

        // audit log for group creation
        auditService.logGroupCreation(tenantId, group.getUserGroupId(), userEmail,
                "Group created: " + group.getGroupName());

        return mapToDTO(group);
    }

    /**
     * get all groups for a tenant
     *
     * @param providedTenantId tenant id (optional)
     * @param activeOnly if true, return only active groups
     * @return list of groups
     */
    @Transactional(readOnly = true)
    public List<GroupDTO> getAllGroups(UUID providedTenantId, boolean activeOnly) {
        UUID tenantId = resolveTenantId(providedTenantId);

        log.info(activeOnly ? "Getting all active groups for tenant: {}" : "Getting all groups for tenant: {}", tenantId);

        List<Group> groups = activeOnly 
                ? groupRepository.findActiveByTenantId(tenantId)
                : groupRepository.findAllByTenantId(tenantId);

        return groups.stream()
                .map(this::mapToDTO)
                .collect(Collectors.toList());
    }

    /**
     * get group by id
     *
     * @param groupId group id
     * @param providedTenantId tenant id (optional)
     * @return group dto
     */
    @Transactional(readOnly = true)
    public GroupDTO getGroupById(UUID groupId, UUID providedTenantId) {
        UUID tenantId = resolveTenantId(providedTenantId);

        log.info("Getting group: {} for tenant: {}", groupId, tenantId);

        Group group = groupRepository.findByGroupIdAndTenantId(groupId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Group not found: " + groupId));

        return mapToDTO(group);
    }

    /**
     * update group
     *
     * @param groupId group id
     * @param request update request
     * @param providedTenantId tenant id (optional)
     * @return updated group dto
     */
    @Transactional
    public GroupDTO updateGroup(UUID groupId, UpdateGroupRequest request, UUID providedTenantId) {
        UUID tenantId = resolveTenantId(providedTenantId);
        String userEmail = resolveActorEmail();

        log.info("Updating group: {} for tenant: {} by user: {}", groupId, tenantId, userEmail);

        // get existing group
        Group group = groupRepository.findByGroupIdAndTenantId(groupId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Group not found: " + groupId));

        // update fields if provided
        if (request.getGroupName() != null && !request.getGroupName().equals(group.getGroupName())) {
            // check if new name already exists
            if (groupRepository.existsByGroupNameAndTenantId(request.getGroupName(), tenantId)) {
                throw new ResourceAlreadyExistsException("Group name already exists: " + request.getGroupName());
            }
            group.setGroupName(request.getGroupName());
        }

        if (request.getDescription() != null) {
            group.setDescription(request.getDescription());
        }

        if (request.getIsActive() != null) {
            group.setIsActive(request.getIsActive());
        }

        group.setUpdatedBy(userEmail);
        // updatedAtUTC is automatically set by @PreUpdate

        group = groupRepository.save(group);
        log.info("Group updated successfully: {}", group.getUserGroupId());

        // audit log for group update
        auditService.logGroupUpdate(tenantId, group.getUserGroupId(), userEmail,
                "Group updated: " + group.getGroupName());

        return mapToDTO(group);
    }

    /**
     * soft delete group
     *
     * @param groupId group id
     * @param providedTenantId tenant id (optional)
     */
    @Transactional
    public void deleteGroup(UUID groupId, UUID providedTenantId) {
        UUID tenantId = resolveTenantId(providedTenantId);
        String userEmail = resolveActorEmail();

        log.info("Deleting group: {} for tenant: {} by user: {}", groupId, tenantId, userEmail);

        // get existing group
        Group group = groupRepository.findByGroupIdAndTenantId(groupId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Group not found: " + groupId));

        // soft delete
        group.setIsDeleted(true);
        group.setDeletedAtUTC(LocalDateTime.now());
        group.setDeletedBy(userEmail);
        group.setUpdatedBy(userEmail);

        groupRepository.save(group);
        log.info("Group soft deleted successfully: {}", groupId);

        // audit log for group deletion
        auditService.logGroupDeletion(tenantId, group.getUserGroupId(), userEmail,
                "Group deleted: " + group.getGroupName());
    }

    /**
     * map group entity to dto
     */
    private GroupDTO mapToDTO(Group group) {
        return GroupDTO.builder()
                .groupId(group.getUserGroupId())
                .tenantId(group.getTenantId())
                .groupName(group.getGroupName())
                .description(group.getDescription())
                .isActive(group.getIsActive())
                .createdAtUTC(group.getCreatedAtUTC())
                .createdBy(group.getCreatedBy())
                .updatedAtUTC(group.getUpdatedAtUTC())
                .updatedBy(group.getUpdatedBy())
                .build();
    }
}


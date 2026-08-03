package com.iam.service;

import com.iam.dto.AddGroupMemberRequest;
import com.iam.dto.GroupMemberDTO;
import com.iam.entity.Group;
import com.iam.entity.User;
import com.iam.entity.UserGroup;
import com.iam.exception.ResourceAlreadyExistsException;
import com.iam.exception.ResourceNotFoundException;
import com.iam.repository.GroupRepository;
import com.iam.repository.UserGroupRepository;
import com.iam.repository.UserRepository;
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
 * service for managing group members
 * handles adding and removing users from groups
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class GroupMemberService {

    private final UserGroupRepository userGroupRepository;
    private final GroupRepository groupRepository;
    private final UserRepository userRepository;
    private final SecurityContextService securityContextService;
    private final AuditService auditService;

    /**
     * add user to group
     */
    @Transactional
    public GroupMemberDTO addMember(UUID groupId, AddGroupMemberRequest request, UUID providedTenantId) {
        UUID tenantId = resolveTenantId(providedTenantId);
        String userEmail = resolveActorEmail();

        log.info("Adding user: {} to group: {} for tenant: {} by user: {}", 
            request.getUserId(), groupId, tenantId, userEmail);

        // validate group exists
        Group group = groupRepository.findByGroupIdAndTenantId(groupId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Group not found: " + groupId));

        // validate user exists and belongs to same tenant
        User user = userRepository.findByIdAndCustomerId(request.getUserId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + request.getUserId()));

        // check if user is already in group (active, non-deleted)
        if (userGroupRepository.isUserInGroup(request.getUserId(), groupId)) {
            throw new ResourceAlreadyExistsException("User is already a member of this group");
        }

        // Check if there's a soft-deleted membership to restore
        // NOTE: Due to UNIQUE constraint on (UserGroupId, UserId), we MUST restore rather than create new
        // The database schema enforces one record per (user, group) pair regardless of soft-delete status
        Optional<UserGroup> existingMembership = userGroupRepository.findByUserIdAndGroupIdIncludingDeleted(request.getUserId(), groupId);

        UserGroup membership;
        LocalDateTime now = LocalDateTime.now();

        if (existingMembership.isPresent() && existingMembership.get().getIsDeleted()) {
            // Restore the soft-deleted membership
            membership = existingMembership.get();
            membership.setIsActive(true);
            membership.setIsDeleted(false);
            membership.setDeletedAtUTC(null);
            membership.setDeletedBy(null);
            membership.setUpdatedAtUTC(now);
            membership.setUpdatedBy(userEmail);
            log.info("Restoring soft-deleted membership for user {} in group {}", request.getUserId(), groupId);
        } else {
            // Create new membership
            membership = UserGroup.builder()
                    .tenantId(tenantId)
                    .userGroupId(groupId)
                    .userId(request.getUserId())
                    .isActive(true)
                    .isDeleted(false)
                    .createdAtUTC(now)
                    .updatedAtUTC(now)
                    .createdBy(userEmail)
                    .updatedBy(userEmail)
                    .build();
            log.info("Creating new membership for user {} in group {}", request.getUserId(), groupId);
        }

        membership = userGroupRepository.save(membership);
        log.info("User {} added to group {} successfully", request.getUserId(), groupId);

        // audit log
        auditService.logGroupMemberAdded(tenantId, groupId, request.getUserId(), userEmail,
                String.format("User %s added to group %s", user.getEmail(), group.getGroupName()));

        return mapToDTO(membership, user);
    }

    /**
     * remove user from group (soft delete)
     */
    @Transactional
    public void removeMember(UUID groupId, UUID userId, UUID providedTenantId) {
        UUID tenantId = resolveTenantId(providedTenantId);
        String actorEmail = resolveActorEmail();

        log.info("Removing user: {} from group: {} for tenant: {} by user: {}",
            userId, groupId, tenantId, actorEmail);

        // validate group exists
        Group group = groupRepository.findByGroupIdAndTenantId(groupId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Group not found: " + groupId));

        // validate user exists with proper tenant isolation
        User user = userRepository.findByIdAndCustomerId(userId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        // find membership
        UserGroup membership = userGroupRepository.findByUserIdAndGroupId(userId, groupId)
                .orElseThrow(() -> new ResourceNotFoundException("User is not a member of this group"));

        // soft delete
        LocalDateTime now = LocalDateTime.now();
        membership.setIsDeleted(true);
        membership.setDeletedAtUTC(now);
        membership.setDeletedBy(actorEmail);
        membership.setUpdatedAtUTC(now);
        membership.setUpdatedBy(actorEmail);

        userGroupRepository.save(membership);
        log.info("User {} removed from group {} successfully", userId, groupId);

        // audit log - user is guaranteed to exist at this point
        auditService.logGroupMemberRemoved(tenantId, groupId, userId, actorEmail,
                String.format("User %s removed from group %s", user.getEmail(), group.getGroupName()));
    }

    /**
     * get all members of a group
     */
    @Transactional(readOnly = true)
    public List<GroupMemberDTO> getGroupMembers(UUID groupId, UUID providedTenantId) {
        UUID tenantId = resolveTenantId(providedTenantId);

        log.info("Getting members for group: {} tenant: {}", groupId, tenantId);

        // validate group exists
        groupRepository.findByGroupIdAndTenantId(groupId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Group not found: " + groupId));

        // get all active memberships
        List<UserGroup> memberships = userGroupRepository.findActiveByGroupId(groupId);

        if (memberships.isEmpty()) {
            return List.of();
        }

        // batch fetch all users in a single query to avoid N+1
        List<UUID> userIds = memberships.stream()
                .map(UserGroup::getUserId)
                .collect(Collectors.toList());

        List<User> users = userRepository.findAllByIdIn(userIds);

        // create lookup map for O(1) access
        var userMap = users.stream()
                .collect(Collectors.toMap(User::getUserId, user -> user));

        // map to DTOs with user details
        return memberships.stream()
                .map(membership -> {
                    User user = userMap.get(membership.getUserId());
                    return mapToDTO(membership, user);
                })
                .collect(Collectors.toList());
    }

    private GroupMemberDTO mapToDTO(UserGroup membership, User user) {
        return GroupMemberDTO.builder()
                .membershipId(membership.getUserGroupMemberId())
                .groupId(membership.getUserGroupId())
                .userId(membership.getUserId())
                .userEmail(user != null ? user.getEmail() : null)
                .displayName(user != null ? user.getDisplayName() : null)
                .isActive(membership.getIsActive())
                .createdAtUTC(membership.getCreatedAtUTC())
                .createdBy(membership.getCreatedBy())
                .build();
    }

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

    private String resolveActorEmail() {
        String userEmail = securityContextService.getUserEmail();
        return userEmail != null ? userEmail : "system";
    }
}


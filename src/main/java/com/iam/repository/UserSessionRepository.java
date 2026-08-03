package com.iam.repository;

import com.iam.entity.UserSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * qcell
 * repository for user session entity
 * manages active user sessions for security monitoring
 * note: fabric schema uses sessionId as unique identifier (no session_token field)
 */
@Repository
public interface UserSessionRepository extends JpaRepository<UserSession, UUID> {

    /**
     * find session by session id
     */
    Optional<UserSession> findBySessionId(UUID sessionId);

    /**
     * find active sessions for a user
     */
    @Query("SELECT s FROM UserSession s WHERE s.userId = :userId AND s.isActive = true AND s.expiresAtUTC > :now AND s.isDeleted = false ORDER BY s.createdAtUTC DESC")
    List<UserSession> findActiveByUserId(@Param("userId") UUID userId, @Param("now") LocalDateTime now);

    /**
     * find all sessions for a user
     */
    @Query("SELECT s FROM UserSession s WHERE s.userId = :userId AND s.isDeleted = false ORDER BY s.createdAtUTC DESC")
    List<UserSession> findByUserId(@Param("userId") UUID userId);

    /**
     * find expired sessions for cleanup
     */
    @Query("SELECT s FROM UserSession s WHERE s.isActive = true AND s.expiresAtUTC <= :now AND s.isDeleted = false")
    List<UserSession> findExpiredSessions(@Param("now") LocalDateTime now);

    /**
     * invalidate session by session id
     */
    @Modifying
    @Query("UPDATE UserSession s SET s.isActive = false, s.updatedAtUTC = :updatedAt WHERE s.sessionId = :sessionId")
    void invalidateSession(@Param("sessionId") UUID sessionId, @Param("updatedAt") LocalDateTime updatedAt);

    /**
     * invalidate all sessions for a user
     */
    @Modifying
    @Query("UPDATE UserSession s SET s.isActive = false, s.updatedAtUTC = :updatedAt WHERE s.userId = :userId AND s.isActive = true")
    void invalidateAllUserSessions(@Param("userId") UUID userId, @Param("updatedAt") LocalDateTime updatedAt);

    /**
     * count active sessions for a user
     */
    @Query("SELECT COUNT(s) FROM UserSession s WHERE s.userId = :userId AND s.isActive = true AND s.expiresAtUTC > :now AND s.isDeleted = false")
    long countActiveByUserId(@Param("userId") UUID userId, @Param("now") LocalDateTime now);

    /**
     * soft delete expired sessions (cleanup)
     */
    @Modifying
    @Query("UPDATE UserSession s SET s.isDeleted = true, s.deletedAtUTC = :deletedAt WHERE s.expiresAtUTC < :cutoffDate AND s.isDeleted = false")
    void deleteExpiredSessions(@Param("cutoffDate") LocalDateTime cutoffDate, @Param("deletedAt") LocalDateTime deletedAt);
}


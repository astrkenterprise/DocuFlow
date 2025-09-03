package com.docuflow.repository;

import com.docuflow.model.ChatSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ChatSessionRepository extends JpaRepository<ChatSession, Long> {
    
    Optional<ChatSession> findBySessionId(String sessionId);
    
    List<ChatSession> findByOrganizationId(Long organizationId);
    
    List<ChatSession> findByOrganizationIdOrderByUpdatedAtDesc(Long organizationId);
    
    List<ChatSession> findByUserIdentifier(String userIdentifier);
    
    long countByOrganizationId(Long organizationId);
    
    long countByOrganizationIdAndCreatedAtAfter(Long organizationId, LocalDateTime date);
    
    @Query("SELECT cs FROM ChatSession cs LEFT JOIN FETCH cs.messages WHERE cs.sessionId = :sessionId")
    Optional<ChatSession> findBySessionIdWithMessages(@Param("sessionId") String sessionId);
    
    @Query("SELECT cs FROM ChatSession cs WHERE cs.organization.id = :organizationId AND cs.updatedAt >= :since")
    List<ChatSession> findRecentSessions(@Param("organizationId") Long organizationId, @Param("since") LocalDateTime since);
}
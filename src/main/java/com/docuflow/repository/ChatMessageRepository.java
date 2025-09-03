package com.docuflow.repository;

import com.docuflow.model.ChatMessage;
import com.docuflow.model.ChatSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    
    List<ChatMessage> findByChatSession(ChatSession chatSession);
    
    List<ChatMessage> findByChatSessionOrderByCreatedAtAsc(ChatSession chatSession);
    
    List<ChatMessage> findByChatSessionOrderByCreatedAtDesc(ChatSession chatSession);
    
    void deleteByChatSession(ChatSession chatSession);
    
    long countByChatSession(ChatSession chatSession);
    
    @Query("SELECT COUNT(cm) FROM ChatMessage cm WHERE cm.chatSession.organization.id = :organizationId")
    long countByOrganizationId(@Param("organizationId") Long organizationId);
    
    @Query("SELECT COUNT(cm) FROM ChatMessage cm WHERE cm.chatSession.organization.id = :organizationId AND cm.createdAt >= :date")
    long countByOrganizationIdAndCreatedAtAfter(@Param("organizationId") Long organizationId, @Param("date") LocalDateTime date);
    
    @Query("SELECT cm FROM ChatMessage cm WHERE cm.chatSession.organization.id = :organizationId ORDER BY cm.createdAt DESC")
    List<ChatMessage> findByOrganizationIdOrderByCreatedAtDesc(@Param("organizationId") Long organizationId);
}
package com.docuflow.controller;

import com.docuflow.dto.ChatRequest;
import com.docuflow.dto.ChatResponse;
import com.docuflow.model.ChatMessage;
import com.docuflow.model.ChatSession;
import com.docuflow.service.ChatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/chat")
@RequiredArgsConstructor
@Slf4j
public class ChatController {
    
    private final ChatService chatService;
    
    @PostMapping("/message")
    public ResponseEntity<ChatResponse> sendMessage(@Valid @RequestBody ChatRequest request) {
        try {
            String response = chatService.processMessage(
                    request.getMessage(),
                    request.getOrganizationId(),
                    request.getSessionId(),
                    request.getUserIdentifier()
            );
            
            ChatResponse chatResponse = new ChatResponse(
                    response,
                    request.getSessionId(),
                    LocalDateTime.now(),
                    null // Could be enhanced to return the number of documents used
            );
            
            log.info("Processed chat message for session: {}", request.getSessionId());
            
            return ResponseEntity.ok(chatResponse);
            
        } catch (Exception e) {
            log.error("Error processing chat message: {}", e.getMessage(), e);
            
            ChatResponse errorResponse = new ChatResponse(
                    "I apologize, but I encountered an error while processing your message. Please try again.",
                    request.getSessionId(),
                    LocalDateTime.now(),
                    0
            );
            
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }
    
    @GetMapping("/sessions")
    public ResponseEntity<List<ChatSession>> getChatSessions(@RequestParam Long organizationId) {
        try {
            List<ChatSession> sessions = chatService.getChatSessions(organizationId);
            return ResponseEntity.ok(sessions);
            
        } catch (Exception e) {
            log.error("Error getting chat sessions: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }
    
    @GetMapping("/sessions/{sessionId}/messages")
    public ResponseEntity<List<ChatMessage>> getChatHistory(@PathVariable String sessionId) {
        try {
            List<ChatMessage> messages = chatService.getChatHistory(sessionId);
            return ResponseEntity.ok(messages);
            
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
            
        } catch (Exception e) {
            log.error("Error getting chat history: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }
    
    @PostMapping("/sessions/new")
    public ResponseEntity<Map<String, String>> createNewSession(@RequestParam Long organizationId,
                                                               @RequestParam(required = false) String userIdentifier) {
        String sessionId = UUID.randomUUID().toString();
        
        Map<String, String> response = Map.of(
                "sessionId", sessionId,
                "organizationId", organizationId.toString(),
                "userIdentifier", userIdentifier != null ? userIdentifier : "anonymous"
        );
        
        log.info("Created new chat session: {} for organization: {}", sessionId, organizationId);
        
        return ResponseEntity.ok(response);
    }
    
    @DeleteMapping("/sessions/{sessionId}/clear")
    public ResponseEntity<Map<String, String>> clearChatSession(@PathVariable String sessionId) {
        try {
            chatService.clearChatSession(sessionId);
            
            Map<String, String> response = Map.of(
                    "message", "Chat session history cleared",
                    "sessionId", sessionId
            );
            
            return ResponseEntity.ok(response);
            
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
            
        } catch (Exception e) {
            log.error("Error clearing chat session: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }
    
    @DeleteMapping("/sessions/{sessionId}")
    public ResponseEntity<Void> deleteChatSession(@PathVariable String sessionId) {
        try {
            chatService.deleteChatSession(sessionId);
            return ResponseEntity.noContent().build();
            
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
            
        } catch (Exception e) {
            log.error("Error deleting chat session: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }
    
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getChatStats(@RequestParam Long organizationId) {
        try {
            Map<String, Object> stats = chatService.getChatStats(organizationId);
            return ResponseEntity.ok(stats);
            
        } catch (Exception e) {
            log.error("Error getting chat stats: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }
}
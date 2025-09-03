package com.docuflow.service;

import com.docuflow.model.ChatMessage;
import com.docuflow.model.ChatSession;
import com.docuflow.model.Documentation;
import com.docuflow.model.Organization;
import com.docuflow.repository.ChatMessageRepository;
import com.docuflow.repository.ChatSessionRepository;
import com.docuflow.repository.OrganizationRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.theokanning.openai.completion.chat.ChatCompletionRequest;
import com.theokanning.openai.completion.chat.ChatCompletionChoice;
import com.theokanning.openai.service.OpenAiService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ChatService {
    
    private final OpenAiService openAiService;
    private final ChatSessionRepository chatSessionRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final OrganizationRepository organizationRepository;
    private final DocumentationService documentationService;
    private final ObjectMapper objectMapper;
    
    @Value("${docuflow.openai.model}")
    private String model;
    
    @Value("${docuflow.openai.max-tokens}")
    private int maxTokens;
    
    @Value("${docuflow.chat.max-history}")
    private int maxHistory;
    
    @Value("${docuflow.chat.context-window}")
    private int contextWindow;
    
    @Value("${docuflow.chat.similarity-threshold}")
    private double similarityThreshold;

    private static final String SESSION_NOT_FOUND = "Session not found: %s";
    
    @Transactional
    public String processMessage(String message, Long organizationId, String sessionId, String userIdentifier) {
        if (openAiService == null) {
            return "I apologize, but the AI service is not configured. Please contact your administrator.";
        }
        
        try {
            log.info("Processing chat message for organization: {}, session: {}", organizationId, sessionId);
            
            // Get or create chat session
            ChatSession chatSession = getOrCreateChatSession(organizationId, sessionId, userIdentifier);
            
            // Find relevant documentation using RAG
            List<Documentation> relevantDocs = findRelevantDocumentation(message, organizationId);
            
            // Get conversation history
            List<ChatMessage> history = getConversationHistory(chatSession);
            
            // Generate response using AI
            String response = generateAIResponse(message, relevantDocs, history, organizationId);
            
            // Save the conversation
            saveChatMessage(chatSession, message, response, relevantDocs);
            
            log.info("Successfully processed chat message for session: {}", sessionId);
            return response;
            
        } catch (Exception e) {
            log.error("Error processing chat message: {}", e.getMessage(), e);
            return "I apologize, but I encountered an error while processing your message. Please try again.";
        }
    }
    
    private ChatSession getOrCreateChatSession(Long organizationId, String sessionId, String userIdentifier) {
        return chatSessionRepository.findBySessionId(sessionId)
                .orElseGet(() -> {
                    Organization organization = organizationRepository.findById(organizationId)
                            .orElseThrow(() -> new IllegalArgumentException("Organization not found: " + organizationId));
                    
                    ChatSession newSession = new ChatSession();
                    newSession.setSessionId(sessionId);
                    newSession.setOrganization(organization);
                    newSession.setUserIdentifier(userIdentifier);
                    
                    return chatSessionRepository.save(newSession);
                });
    }
    
    private List<Documentation> findRelevantDocumentation(String message, Long organizationId) {
        try {
            // Use semantic search to find relevant documentation
            List<Documentation> similarDocs = documentationService.findSimilarDocuments(message, organizationId, 5);
            
            log.debug("Found {} relevant documents for query: {}", similarDocs.size(), message);
            return similarDocs;
            
        } catch (Exception e) {
            log.warn("Error finding relevant documentation: {}", e.getMessage());
            return Collections.emptyList();
        }
    }
    
    private List<ChatMessage> getConversationHistory(ChatSession chatSession) {
        return chatMessageRepository.findByChatSessionOrderByCreatedAtDesc(chatSession)
                .stream()
                .limit(maxHistory)
                .sorted(Comparator.comparing(ChatMessage::getCreatedAt))
                .collect(Collectors.toList());
    }
    
    private String generateAIResponse(String message, List<Documentation> relevantDocs, 
                                    List<ChatMessage> history, Long organizationId) {
        
        // Build context from relevant documentation
        String context = buildContext(relevantDocs);
        
        // Build conversation history
        String conversationHistory = buildConversationHistory(history);
        
        // Create system prompt
        String systemPrompt = createSystemPrompt(organizationId, context);
        
        // Create user prompt
        String userPrompt = createUserPrompt(message, conversationHistory);
        
        // Call OpenAI
        ChatCompletionRequest request = ChatCompletionRequest.builder()
                .model(model)
                .messages(Arrays.asList(
                    new com.theokanning.openai.completion.chat.ChatMessage("system", systemPrompt),
                    new com.theokanning.openai.completion.chat.ChatMessage("user", userPrompt)
                ))
                .maxTokens(maxTokens)
                .temperature(0.7)
                .build();
        
        ChatCompletionChoice choice = openAiService.createChatCompletion(request).getChoices().getFirst();
        return choice.getMessage().getContent().trim();
    }
    
    private String buildContext(List<Documentation> relevantDocs) {
        if (relevantDocs.isEmpty()) {
            return "No specific documentation found for this query.";
        }
        
        StringBuilder context = new StringBuilder();
        context.append("Relevant documentation from the codebase:\n\n");
        
        for (int i = 0; i < relevantDocs.size(); i++) {
            Documentation doc = relevantDocs.get(i);
            context.append(String.format("Document %d:%n", i + 1));
            context.append(String.format("File: %s\n", doc.getCodeFile().getFilePath()));
            context.append(String.format("Language: %s\n", doc.getCodeFile().getLanguage()));
            context.append(String.format("Summary: %s\n", doc.getSummary()));
            
            // Include part of the content, but limit length
            String content = doc.getContent();
            if (content != null && content.length() > 1000) {
                content = content.substring(0, 1000) + "...";
            }
            context.append("Content: ").append(content).append(System.lineSeparator()).append(System.lineSeparator());
        }
        
        return context.toString();
    }
    
    private String buildConversationHistory(List<ChatMessage> history) {
        if (history.isEmpty()) {
            return "";
        }
        
        StringBuilder historyBuilder = new StringBuilder();
        historyBuilder.append("Previous conversation:\n");
        
        for (ChatMessage msg : history) {
            historyBuilder.append(String.format("User: %s\n", msg.getMessage()));
            if (msg.getResponse() != null) {
                historyBuilder.append(String.format("Assistant: %s\n", msg.getResponse()));
            }
            historyBuilder.append("\n");
        }
        
        return historyBuilder.toString();
    }
    
    private String createSystemPrompt(Long organizationId, String context) {
        Organization org = organizationRepository.findById(organizationId).orElse(null);
        String orgName = org != null ? org.getName() : "the organization";
        
        return String.format("""
            You are DocuFlow AI, an intelligent assistant specialized in helping developers understand and navigate codebases.
            
            You are currently assisting developers from %s with questions about their codebase.
            
            Your capabilities:
            - Answer questions about code structure, architecture, and functionality
            - Explain how different components work together
            - Help with debugging and problem-solving
            - Provide implementation guidance and best practices
            - Suggest improvements and optimizations
            
            Guidelines:
            - Base your responses on the provided documentation context
            - Be specific and technical when appropriate
            - Include code examples when helpful
            - If you don't know something specific about their codebase, say so
            - Ask clarifying questions if needed
            - Be concise but thorough
            
            Context from the codebase:
            %s
            
            Always prioritize information from the provided context over general knowledge when answering questions about this specific codebase.
            """, orgName, context);
    }
    
    private String createUserPrompt(String message, String conversationHistory) {
        if (conversationHistory.isEmpty()) {
            return message;
        }
        
        return String.format("""
            %s
            
            Current question: %s
            """, conversationHistory, message);
    }
    
    private void saveChatMessage(ChatSession chatSession, String message, String response, 
                               List<Documentation> relevantDocs) {
        try {
            ChatMessage chatMessage = new ChatMessage();
            chatMessage.setChatSession(chatSession);
            chatMessage.setMessage(message);
            chatMessage.setResponse(response);
            
            // Save context used for this response
            if (!relevantDocs.isEmpty()) {
                Map<String, Object> contextData = new HashMap<>();
                contextData.put("documentsUsed", relevantDocs.size());
                contextData.put("documents", relevantDocs.stream()
                    .map(doc -> Map.of(
                        "id", doc.getId(),
                        "filePath", doc.getCodeFile().getFilePath(),
                        "language", doc.getCodeFile().getLanguage()
                    ))
                    .collect(Collectors.toList()));
                
                chatMessage.setContextUsed(objectMapper.writeValueAsString(contextData));
            }
            
            chatMessageRepository.save(chatMessage);
            
        } catch (JsonProcessingException e) {
            log.warn("Error serializing context data: {}", e.getMessage());
        }
    }
    
    @Transactional(readOnly = true)
    public List<ChatSession> getChatSessions(Long organizationId) {
        return chatSessionRepository.findByOrganizationIdOrderByUpdatedAtDesc(organizationId);
    }
    
    @Transactional(readOnly = true)
    public List<ChatMessage> getChatHistory(String sessionId) {
        ChatSession session = chatSessionRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new IllegalArgumentException(String.format(SESSION_NOT_FOUND, sessionId)));
        
        return chatMessageRepository.findByChatSessionOrderByCreatedAtAsc(session);
    }
    
    @Transactional
    public void clearChatSession(String sessionId) {
        ChatSession session = chatSessionRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new IllegalArgumentException(String.format(SESSION_NOT_FOUND, sessionId)));
        
        chatMessageRepository.deleteByChatSession(session);
        log.info("Cleared chat history for session: {}", sessionId);
    }
    
    @Transactional
    public void deleteChatSession(String sessionId) {
        ChatSession session = chatSessionRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new IllegalArgumentException(String.format(SESSION_NOT_FOUND, sessionId)));
        
        chatMessageRepository.deleteByChatSession(session);
        chatSessionRepository.delete(session);
        log.info("Deleted chat session: {}", sessionId);
    }
    
    @Transactional(readOnly = true)
    public Map<String, Object> getChatStats(Long organizationId) {
        Map<String, Object> stats = new HashMap<>();
        
        long totalSessions = chatSessionRepository.countByOrganizationId(organizationId);
        long totalMessages = chatMessageRepository.countByOrganizationId(organizationId);
        
        // Get recent activity
        LocalDateTime weekAgo = LocalDateTime.now().minusDays(7);
        long recentSessions = chatSessionRepository.countByOrganizationIdAndCreatedAtAfter(organizationId, weekAgo);
        long recentMessages = chatMessageRepository.countByOrganizationIdAndCreatedAtAfter(organizationId, weekAgo);
        
        stats.put("totalSessions", totalSessions);
        stats.put("totalMessages", totalMessages);
        stats.put("recentSessions", recentSessions);
        stats.put("recentMessages", recentMessages);
        stats.put("averageMessagesPerSession", totalSessions > 0 ? (double) totalMessages / totalSessions : 0);
        
        return stats;
    }
}
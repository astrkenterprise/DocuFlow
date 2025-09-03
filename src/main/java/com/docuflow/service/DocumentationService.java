package com.docuflow.service;

import com.docuflow.model.CodeFile;
import com.docuflow.model.ConnectorConfig;
import com.docuflow.model.Documentation;
import com.docuflow.repository.DocumentationRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.theokanning.openai.completion.chat.ChatCompletionRequest;
import com.theokanning.openai.completion.chat.ChatMessage;
import com.theokanning.openai.completion.chat.ChatMessageRole;
import com.theokanning.openai.embedding.EmbeddingRequest;
import com.theokanning.openai.service.OpenAiService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
@Slf4j
public class DocumentationService {
    
    private final OpenAiService openAiService;
    private final DocumentationRepository documentationRepository;
    private final OfflineDocumentationService offlineDocumentationService;
    private final ComplianceService complianceService;
    private final ObjectMapper objectMapper;
    
    @Value("${docuflow.openai.model}")
    private String model;
    
    @Value("${docuflow.openai.max-tokens}")
    private int maxTokens;
    
    private final ConnectorService connectorService;
    
    @Async
    @Transactional
    public CompletableFuture<Documentation> generateDocumentation(CodeFile codeFile) {
        // Get organization from code file's repository
        var organization = codeFile.getBranch().getRepository().getOrganization();
        
        // Check if compliance requires offline mode
        if (complianceService.isOfflineModeRequired(organization)) {
            log.info("Compliance requires offline mode for organization: {}, using offline documentation generation", 
                    organization.getName());
            complianceService.auditLog(organization.getName(), "OFFLINE_DOCUMENTATION", 
                    "Generated offline documentation for file: " + codeFile.getFilePath());
            return offlineDocumentationService.generateOfflineDocumentation(codeFile);
        }
        
        // Check if AI processing is allowed
        if (!complianceService.isAiProcessingAllowed(organization)) {
            log.warn("AI processing not allowed for organization: {}, falling back to offline documentation", 
                    organization.getName());
            complianceService.auditLog(organization.getName(), "AI_PROCESSING_BLOCKED", 
                    "AI processing blocked, using offline documentation for file: " + codeFile.getFilePath());
            return offlineDocumentationService.generateOfflineDocumentation(codeFile);
        }
        
        if (openAiService == null) {
            log.warn("OpenAI service not configured, falling back to offline documentation generation");
            return offlineDocumentationService.generateOfflineDocumentation(codeFile);
        }
        
        try {
            log.info("Generating AI-powered documentation for file: {}", codeFile.getFilePath());
            complianceService.auditLog(organization.getName(), "AI_DOCUMENTATION", 
                    "Generated AI documentation for file: " + codeFile.getFilePath());
            
            // Create or update documentation
            Documentation documentation = codeFile.getDocumentation();
            if (documentation == null) {
                documentation = new Documentation();
                documentation.setCodeFile(codeFile);
            }
            
            documentation.setStatus(Documentation.DocumentationStatus.PROCESSING);
            documentation = documentationRepository.save(documentation);
            
            // Generate documentation content
            String prompt = createDocumentationPrompt(codeFile);
            String generatedContent = callOpenAI(prompt);
            
            // Generate summary
            String summaryPrompt = createSummaryPrompt(generatedContent);
            String summary = callOpenAI(summaryPrompt);
            
            // Generate embeddings
            String embeddingData = generateEmbeddingData(generatedContent + " " + summary);
            
            // Update documentation
            documentation.setTitle(generateTitle(codeFile));
            documentation.setContent(generatedContent);
            documentation.setSummary(summary);
            documentation.setEmbeddingData(embeddingData);
            documentation.setStatus(Documentation.DocumentationStatus.COMPLETED);
            documentation.setAiGeneratedAt(LocalDateTime.now());
            
            documentation = documentationRepository.save(documentation);
            
            log.info("Successfully generated documentation for file: {}", codeFile.getFilePath());
            
            // Auto-sync to configured connectors
            syncToConnectors(documentation);
            
            return CompletableFuture.completedFuture(documentation);
            
        } catch (Exception e) {
            log.error("Error generating documentation for file {}: {}", codeFile.getFilePath(), e.getMessage(), e);
            
            // Update status to failed
            Documentation documentation = codeFile.getDocumentation();
            if (documentation != null) {
                documentation.setStatus(Documentation.DocumentationStatus.FAILED);
                documentationRepository.save(documentation);
            }
            
            throw new RuntimeException("Failed to generate documentation", e);
        }
    }
    
    private String createDocumentationPrompt(CodeFile codeFile) {
        return String.format("""
            Please analyze the following %s code and generate comprehensive documentation.
            
            File: %s
            Language: %s
            
            Code:
            ```%s
            %s
            ```
            
            Please provide:
            1. A clear overview of what this code does
            2. Key components, classes, functions, and their purposes
            3. Important algorithms or business logic
            4. Dependencies and relationships
            5. Usage examples where applicable
            6. Any notable patterns or architectural decisions
            
            Format the response in clean markdown with appropriate headers and code examples.
            """, 
            codeFile.getLanguage(), 
            codeFile.getFilePath(), 
            codeFile.getLanguage(),
            codeFile.getLanguage(),
            codeFile.getContent());
    }
    
    private String createSummaryPrompt(String documentation) {
        return String.format("""
            Please create a concise summary (2-3 sentences) of the following code documentation:
            
            %s
            
            Focus on the main purpose and key functionality.
            """, documentation);
    }
    
    private String callOpenAI(String prompt) {
        ChatCompletionRequest request = ChatCompletionRequest.builder()
                .model(model)
                .messages(Arrays.asList(
                    new ChatMessage(ChatMessageRole.SYSTEM.value(), 
                        "You are an expert software documentation writer. Create clear, comprehensive, and professional documentation."),
                    new ChatMessage(ChatMessageRole.USER.value(), prompt)
                ))
                .maxTokens(maxTokens)
                .temperature(0.3)
                .build();
        
        return openAiService.createChatCompletion(request)
                .getChoices().get(0).getMessage().getContent();
    }
    
    private String generateEmbeddingData(String text) {
        try {
            EmbeddingRequest request = EmbeddingRequest.builder()
                    .model("text-embedding-ada-002")
                    .input(Arrays.asList(text))
                    .build();
            
            List<Double> embedding = openAiService.createEmbeddings(request)
                    .getData().get(0).getEmbedding();
            
            // Convert to JSON string for cross-database compatibility
            return objectMapper.writeValueAsString(embedding);
            
        } catch (Exception e) {
            log.warn("Failed to generate embedding, returning empty string: {}", e.getMessage());
            return "[]";
        }
    }
    
    private String generateTitle(CodeFile codeFile) {
        String fileName = codeFile.getFileName();
        String language = codeFile.getLanguage();
        
        return String.format("%s - %s Documentation", fileName, 
                language.substring(0, 1).toUpperCase() + language.substring(1));
    }
    
    @Transactional(readOnly = true)
    public List<Documentation> findSimilarDocuments(String query, Long organizationId, int limit) {
        if (openAiService == null) {
            log.warn("OpenAI service not configured, returning empty list");
            return List.of();
        }
        
        try {
            // For now, use text-based search instead of vector similarity
            // TODO: Implement proper vector similarity search with cross-database support
            if (organizationId != null) {
                // For now, use general search and filter by organization
                return documentationRepository.findByOrganizationId(organizationId).stream()
                        .filter(doc -> doc.getContent() != null && 
                               doc.getContent().toLowerCase().contains(query.toLowerCase()))
                        .limit(limit).toList();
            } else {
                // For now, return empty list for general search (would need proper implementation in production)
                return List.of();
            }
            
        } catch (Exception e) {
            log.error("Error finding similar documents: {}", e.getMessage(), e);
            return List.of();
        }
    }
    
    @Transactional(readOnly = true)
    public List<Documentation> findByStatus(Documentation.DocumentationStatus status) {
        return documentationRepository.findByStatus(status);
    }
    
    @Transactional
    public void regenerateDocumentation(Long documentationId) {
        Documentation documentation = documentationRepository.findById(documentationId)
                .orElseThrow(() -> new IllegalArgumentException("Documentation not found: " + documentationId));
        
        generateDocumentation(documentation.getCodeFile());
    }
    
    private void syncToConnectors(Documentation documentation) {
        try {
            // Get organization ID from the documentation
            Long organizationId = documentation.getCodeFile().getBranch().getRepository().getOrganization().getId();
            
            // Get all active connector configurations for this organization
            List<ConnectorConfig> activeConfigs = connectorService.getConnectorConfigs(organizationId, null)
                    .stream()
                    .filter(ConnectorConfig::getIsActive)
                    .toList();
            
            // Sync to each active connector
            for (ConnectorConfig config : activeConfigs) {
                try {
                    connectorService.syncDocumentation(documentation, config.getId());
                    log.debug("Initiated sync for documentation {} to connector {}", 
                            documentation.getId(), config.getConnectorType());
                } catch (Exception e) {
                    log.warn("Failed to initiate sync for documentation {} to connector {}: {}", 
                            documentation.getId(), config.getConnectorType(), e.getMessage());
                }
            }
            
        } catch (Exception e) {
            log.warn("Error initiating connector syncs for documentation {}: {}", 
                    documentation.getId(), e.getMessage());
        }
    }
}
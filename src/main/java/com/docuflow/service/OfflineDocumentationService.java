package com.docuflow.service;

import com.docuflow.model.CodeFile;
import com.docuflow.model.Documentation;
import com.docuflow.repository.DocumentationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Offline documentation service for compliance environments
 * Generates documentation without sending code to external AI services
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OfflineDocumentationService {
    
    private final DocumentationRepository documentationRepository;
    private final CodeAnalysisService codeAnalysisService;
    private final TemplateService templateService;
    
    @Value("${docuflow.compliance.offline-mode:false}")
    private boolean offlineMode;
    
    @Async
    @Transactional
    public CompletableFuture<Documentation> generateOfflineDocumentation(CodeFile codeFile) {
        try {
            log.info("Generating offline documentation for file: {}", codeFile.getFilePath());
            
            // Create or update documentation
            Documentation documentation = codeFile.getDocumentation();
            if (documentation == null) {
                documentation = new Documentation();
                documentation.setCodeFile(codeFile);
            }
            
            documentation.setStatus(Documentation.DocumentationStatus.PROCESSING);
            documentation = documentationRepository.save(documentation);
            
            // Analyze code structure locally
            Map<String, Object> codeAnalysis = codeAnalysisService.analyzeCode(codeFile);
            
            // Generate documentation using templates (no AI)
            String title = generateTitle(codeFile);
            String content = generateTemplateBasedContent(codeFile, codeAnalysis);
            String summary = generateSummary(codeFile, codeAnalysis);
            
            // Update documentation
            documentation.setTitle(title);
            documentation.setContent(content);
            documentation.setSummary(summary);
            documentation.setStatus(Documentation.DocumentationStatus.COMPLETED);
            documentation.setAiGeneratedAt(LocalDateTime.now()); // Still set timestamp for consistency
            
            documentation = documentationRepository.save(documentation);
            
            log.info("Successfully generated offline documentation for file: {}", codeFile.getFilePath());
            return CompletableFuture.completedFuture(documentation);
            
        } catch (Exception e) {
            log.error("Error generating offline documentation for file {}: {}", codeFile.getFilePath(), e.getMessage(), e);
            
            // Update status to failed
            Documentation documentation = codeFile.getDocumentation();
            if (documentation != null) {
                documentation.setStatus(Documentation.DocumentationStatus.FAILED);
                documentationRepository.save(documentation);
            }
            
            throw new RuntimeException("Failed to generate offline documentation", e);
        }
    }
    
    private String generateTitle(CodeFile codeFile) {
        return String.format("%s - %s Documentation", 
                codeFile.getFileName(), 
                codeFile.getLanguage().substring(0, 1).toUpperCase() + codeFile.getLanguage().substring(1));
    }
    
    private String generateTemplateBasedContent(CodeFile codeFile, Map<String, Object> codeAnalysis) {
        return templateService.generateDocumentation(codeFile, codeAnalysis);
    }
    
    private String generateSummary(CodeFile codeFile, Map<String, Object> codeAnalysis) {
        StringBuilder summary = new StringBuilder();
        
        summary.append("This ").append(codeFile.getLanguage()).append(" file contains ");
        
        if (codeAnalysis.containsKey("classes")) {
            var classes = (java.util.List<?>) codeAnalysis.get("classes");
            if (!classes.isEmpty()) {
                summary.append(classes.size()).append(" class(es): ");
                summary.append(String.join(", ", classes.stream()
                        .map(Object::toString)
                        .limit(3)
                        .toList()));
                if (classes.size() > 3) {
                    summary.append(" and ").append(classes.size() - 3).append(" more");
                }
                summary.append(". ");
            }
        }
        
        if (codeAnalysis.containsKey("methods")) {
            var methods = (java.util.List<?>) codeAnalysis.get("methods");
            if (!methods.isEmpty()) {
                summary.append("It implements ").append(methods.size()).append(" method(s) ");
            }
        }
        
        if (codeAnalysis.containsKey("functions")) {
            var functions = (java.util.List<?>) codeAnalysis.get("functions");
            if (!functions.isEmpty()) {
                summary.append("It defines ").append(functions.size()).append(" function(s) ");
            }
        }
        
        summary.append("with ").append(codeFile.getLinesOfCode()).append(" lines of code.");
        
        if (codeAnalysis.containsKey("complexity")) {
            Integer complexity = (Integer) codeAnalysis.get("complexity");
            if (complexity > 10) {
                summary.append(" The code has high complexity (").append(complexity).append(").");
            } else if (complexity > 5) {
                summary.append(" The code has moderate complexity (").append(complexity).append(").");
            } else {
                summary.append(" The code has low complexity (").append(complexity).append(").");
            }
        }
        
        return summary.toString();
    }
    
    public boolean isOfflineModeEnabled() {
        return offlineMode;
    }
}
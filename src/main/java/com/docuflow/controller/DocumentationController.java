package com.docuflow.controller;

import com.docuflow.model.Documentation;
import com.docuflow.repository.DocumentationRepository;
import com.docuflow.service.DocumentationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/documentation")
@RequiredArgsConstructor
@Slf4j
public class DocumentationController {
    
    private final DocumentationRepository documentationRepository;
    private final DocumentationService documentationService;
    
    @GetMapping
    public ResponseEntity<List<Documentation>> getAllDocumentation(
            @RequestParam(required = false) Long organizationId,
            @RequestParam(required = false) Documentation.DocumentationStatus status) {
        
        List<Documentation> documentation;
        
        if (organizationId != null && status != null) {
            documentation = documentationRepository.findByOrganizationId(organizationId)
                    .stream()
                    .filter(doc -> doc.getStatus() == status)
                    .toList();
        } else if (organizationId != null) {
            documentation = documentationRepository.findByOrganizationId(organizationId);
        } else if (status != null) {
            documentation = documentationRepository.findByStatus(status);
        } else {
            documentation = documentationRepository.findAll();
        }
        
        return ResponseEntity.ok(documentation);
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<Documentation> getDocumentation(@PathVariable Long id) {
        return documentationRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
    
    @GetMapping("/search")
    public ResponseEntity<List<Documentation>> searchDocumentation(
            @RequestParam String query,
            @RequestParam(required = false) Long organizationId,
            @RequestParam(defaultValue = "10") int limit) {
        
        try {
            List<Documentation> similarDocs = documentationService.findSimilarDocuments(query, organizationId, limit);
            log.info("Found {} similar documents for query: {}", similarDocs.size(), query);
            
            return ResponseEntity.ok(similarDocs);
            
        } catch (Exception e) {
            log.error("Error searching documentation: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }
    
    @PostMapping("/{id}/regenerate")
    public ResponseEntity<Map<String, Object>> regenerateDocumentation(@PathVariable Long id) {
        try {
            documentationService.regenerateDocumentation(id);
            
            Map<String, Object> response = Map.of(
                "message", "Documentation regeneration initiated",
                "documentationId", id,
                "status", "processing"
            );
            
            log.info("Initiated documentation regeneration for ID: {}", id);
            
            return ResponseEntity.ok(response);
            
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
            
        } catch (Exception e) {
            log.error("Error regenerating documentation: {}", e.getMessage(), e);
            
            Map<String, Object> errorResponse = Map.of(
                "error", "Failed to regenerate documentation",
                "message", e.getMessage()
            );
            
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }
    
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getDocumentationStats(@RequestParam(required = false) Long organizationId) {
        try {
            Map<String, Object> stats = Map.of(
                "total", organizationId != null ? 
                    documentationRepository.findByOrganizationId(organizationId).size() :
                    documentationRepository.count(),
                "pending", documentationRepository.findByStatus(Documentation.DocumentationStatus.PENDING).size(),
                "processing", documentationRepository.findByStatus(Documentation.DocumentationStatus.PROCESSING).size(),
                "completed", documentationRepository.findByStatus(Documentation.DocumentationStatus.COMPLETED).size(),
                "failed", documentationRepository.findByStatus(Documentation.DocumentationStatus.FAILED).size()
            );
            
            return ResponseEntity.ok(stats);
            
        } catch (Exception e) {
            log.error("Error getting documentation stats: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }
    
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteDocumentation(@PathVariable Long id) {
        if (documentationRepository.existsById(id)) {
            documentationRepository.deleteById(id);
            log.info("Deleted documentation with ID: {}", id);
            return ResponseEntity.noContent().build();
        } else {
            return ResponseEntity.notFound().build();
        }
    }
}
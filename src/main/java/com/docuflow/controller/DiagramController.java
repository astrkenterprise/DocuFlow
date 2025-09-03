package com.docuflow.controller;

import com.docuflow.model.Branch;
import com.docuflow.model.Diagram;
import com.docuflow.model.Repository;
import com.docuflow.repository.BranchRepository;
import com.docuflow.repository.DiagramRepository;
import com.docuflow.repository.RepositoryRepository;
import com.docuflow.service.DiagramService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/diagrams")
@RequiredArgsConstructor
@Slf4j
public class DiagramController {
    
    private final DiagramRepository diagramRepository;
    private final RepositoryRepository repositoryRepository;
    private final BranchRepository branchRepository;
    private final DiagramService diagramService;
    
    @GetMapping
    public ResponseEntity<List<Diagram>> getAllDiagrams(
            @RequestParam(required = false) Long organizationId,
            @RequestParam(required = false) Diagram.DiagramType type) {
        
        List<Diagram> diagrams;
        
        if (organizationId != null && type != null) {
            diagrams = diagramRepository.findByOrganizationIdAndType(organizationId, type);
        } else if (organizationId != null) {
            diagrams = diagramRepository.findByOrganizationId(organizationId);
        } else if (type != null) {
            diagrams = diagramRepository.findByType(type);
        } else {
            diagrams = diagramRepository.findAll();
        }
        
        return ResponseEntity.ok(diagrams);
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<Diagram> getDiagram(@PathVariable Long id) {
        return diagramRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
    
    @GetMapping("/repository/{repositoryId}")
    public ResponseEntity<List<Diagram>> getRepositoryDiagrams(
            @PathVariable Long repositoryId,
            @RequestParam(required = false) Diagram.DiagramType type) {
        
        List<Diagram> diagrams;
        
        if (type != null) {
            diagrams = diagramRepository.findByRepositoryIdAndType(repositoryId, type);
        } else {
            diagrams = diagramRepository.findByRepositoryId(repositoryId);
        }
        
        return ResponseEntity.ok(diagrams);
    }
    
    @GetMapping("/branch/{branchId}")
    public ResponseEntity<List<Diagram>> getBranchDiagrams(@PathVariable Long branchId) {
        List<Diagram> diagrams = diagramRepository.findByBranchId(branchId);
        return ResponseEntity.ok(diagrams);
    }
    
    @PostMapping("/architecture/{repositoryId}")
    public ResponseEntity<Map<String, Object>> generateArchitectureDiagram(@PathVariable Long repositoryId) {
        Repository repository = repositoryRepository.findById(repositoryId)
                .orElse(null);
        
        if (repository == null) {
            return ResponseEntity.notFound().build();
        }
        
        try {
            CompletableFuture<Diagram> diagramFuture = diagramService.generateArchitectureDiagram(repository);
            
            Map<String, Object> response = Map.of(
                "message", "Architecture diagram generation initiated",
                "repositoryId", repositoryId,
                "type", "ARCHITECTURE",
                "status", "processing"
            );
            
            log.info("Initiated architecture diagram generation for repository: {}", repositoryId);
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Error generating architecture diagram: {}", e.getMessage(), e);
            
            Map<String, Object> errorResponse = Map.of(
                "error", "Failed to generate architecture diagram",
                "message", e.getMessage()
            );
            
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }
    
    @PostMapping("/class/{branchId}")
    public ResponseEntity<Map<String, Object>> generateClassDiagram(@PathVariable Long branchId) {
        Branch branch = branchRepository.findByIdWithCodeFiles(branchId)
                .orElse(null);
        
        if (branch == null) {
            return ResponseEntity.notFound().build();
        }
        
        try {
            CompletableFuture<Diagram> diagramFuture = diagramService.generateClassDiagram(branch);
            
            Map<String, Object> response = Map.of(
                "message", "Class diagram generation initiated",
                "branchId", branchId,
                "repositoryId", branch.getRepository().getId(),
                "type", "CLASS",
                "status", "processing"
            );
            
            log.info("Initiated class diagram generation for branch: {}", branchId);
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Error generating class diagram: {}", e.getMessage(), e);
            
            Map<String, Object> errorResponse = Map.of(
                "error", "Failed to generate class diagram",
                "message", e.getMessage()
            );
            
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }
    
    @PostMapping("/er/{repositoryId}")
    public ResponseEntity<Map<String, Object>> generateERDiagram(@PathVariable Long repositoryId) {
        Repository repository = repositoryRepository.findById(repositoryId)
                .orElse(null);
        
        if (repository == null) {
            return ResponseEntity.notFound().build();
        }
        
        try {
            CompletableFuture<Diagram> diagramFuture = diagramService.generateERDiagram(repository);
            
            Map<String, Object> response = Map.of(
                "message", "ER diagram generation initiated",
                "repositoryId", repositoryId,
                "type", "ER",
                "status", "processing"
            );
            
            log.info("Initiated ER diagram generation for repository: {}", repositoryId);
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Error generating ER diagram: {}", e.getMessage(), e);
            
            Map<String, Object> errorResponse = Map.of(
                "error", "Failed to generate ER diagram",
                "message", e.getMessage()
            );
            
            return ResponseEntity.internalServerError().body(errorResponse);
        }
    }
    
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteDiagram(@PathVariable Long id) {
        if (diagramRepository.existsById(id)) {
            diagramService.deleteDiagram(id);
            log.info("Deleted diagram with ID: {}", id);
            return ResponseEntity.noContent().build();
        } else {
            return ResponseEntity.notFound().build();
        }
    }
    
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getDiagramStats(@RequestParam(required = false) Long organizationId) {
        try {
            List<Diagram> diagrams = organizationId != null ?
                    diagramRepository.findByOrganizationId(organizationId) :
                    diagramRepository.findAll();
            
            long architectureCount = diagrams.stream().filter(d -> d.getType() == Diagram.DiagramType.ARCHITECTURE).count();
            long classCount = diagrams.stream().filter(d -> d.getType() == Diagram.DiagramType.CLASS).count();
            long erCount = diagrams.stream().filter(d -> d.getType() == Diagram.DiagramType.ER).count();
            long sequenceCount = diagrams.stream().filter(d -> d.getType() == Diagram.DiagramType.SEQUENCE).count();
            long componentCount = diagrams.stream().filter(d -> d.getType() == Diagram.DiagramType.COMPONENT).count();
            
            Map<String, Object> stats = Map.of(
                "total", diagrams.size(),
                "architecture", architectureCount,
                "class", classCount,
                "er", erCount,
                "sequence", sequenceCount,
                "component", componentCount
            );
            
            return ResponseEntity.ok(stats);
            
        } catch (Exception e) {
            log.error("Error getting diagram stats: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }
}
package com.docuflow.controller;

import com.docuflow.dto.RepositoryRequest;
import com.docuflow.model.Organization;
import com.docuflow.model.Repository;
import com.docuflow.repository.OrganizationRepository;
import com.docuflow.repository.RepositoryRepository;
import com.docuflow.service.RepositoryScanner;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/repositories")
@RequiredArgsConstructor
@Slf4j
public class RepositoryController {
    
    private final RepositoryRepository repositoryRepository;
    private final OrganizationRepository organizationRepository;
    private final RepositoryScanner repositoryScanner;
    
    @GetMapping
    public ResponseEntity<List<Repository>> getAllRepositories(
            @RequestParam(required = false) Long organizationId) {
        
        List<Repository> repositories;
        if (organizationId != null) {
            repositories = repositoryRepository.findByOrganizationId(organizationId);
        } else {
            repositories = repositoryRepository.findAll();
        }
        
        return ResponseEntity.ok(repositories);
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<Repository> getRepository(@PathVariable Long id) {
        return repositoryRepository.findByIdWithBranches(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
    
    @PostMapping
    public ResponseEntity<Repository> createRepository(@Valid @RequestBody RepositoryRequest request) {
        try {
            Organization organization = organizationRepository.findById(request.getOrganizationId())
                    .orElseThrow(() -> new IllegalArgumentException("Organization not found: " + request.getOrganizationId()));
            
            // Check if repository already exists
            if (repositoryRepository.findByOrganizationIdAndName(request.getOrganizationId(), request.getName()).isPresent()) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(null);
            }
            
            Repository repository = new Repository();
            repository.setName(request.getName());
            repository.setUrl(request.getUrl());
            repository.setDefaultBranch(request.getDefaultBranch());
            repository.setOrganization(organization);
            repository.setStatus(Repository.RepositoryStatus.ACTIVE);
            
            Repository savedRepository = repositoryRepository.save(repository);
            
            // Trigger initial scan asynchronously
            repositoryScanner.scanRepository(savedRepository.getId());
            
            log.info("Created repository: {} for organization: {}", savedRepository.getName(), organization.getName());
            
            return ResponseEntity.status(HttpStatus.CREATED).body(savedRepository);
            
        } catch (Exception e) {
            log.error("Error creating repository: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    @PutMapping("/{id}")
    public ResponseEntity<Repository> updateRepository(@PathVariable Long id, @Valid @RequestBody RepositoryRequest request) {
        return repositoryRepository.findById(id)
                .map(repository -> {
                    repository.setName(request.getName());
                    repository.setUrl(request.getUrl());
                    repository.setDefaultBranch(request.getDefaultBranch());
                    
                    Repository updatedRepository = repositoryRepository.save(repository);
                    log.info("Updated repository: {}", updatedRepository.getName());
                    
                    return ResponseEntity.ok(updatedRepository);
                })
                .orElse(ResponseEntity.notFound().build());
    }
    
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteRepository(@PathVariable Long id) {
        if (repositoryRepository.existsById(id)) {
            repositoryRepository.deleteById(id);
            log.info("Deleted repository with ID: {}", id);
            return ResponseEntity.noContent().build();
        } else {
            return ResponseEntity.notFound().build();
        }
    }
    
    @PostMapping("/{id}/scan")
    public ResponseEntity<Map<String, Object>> scanRepository(@PathVariable Long id) {
        if (!repositoryRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        
        try {
            CompletableFuture<Void> scanFuture = repositoryScanner.scanRepository(id);
            
            Map<String, Object> response = Map.of(
                "message", "Repository scan initiated",
                "repositoryId", id,
                "status", "scanning"
            );
            
            log.info("Initiated scan for repository: {}", id);
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Error initiating repository scan: {}", e.getMessage(), e);
            
            Map<String, Object> errorResponse = Map.of(
                "error", "Failed to initiate repository scan",
                "message", e.getMessage()
            );
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }
    
    @GetMapping("/{id}/status")
    public ResponseEntity<Map<String, Object>> getRepositoryStatus(@PathVariable Long id) {
        return repositoryRepository.findById(id)
                .map(repository -> {
                    Map<String, Object> status = Map.of(
                        "id", repository.getId(),
                        "name", repository.getName(),
                        "status", repository.getStatus(),
                        "lastScanAt", repository.getLastScanAt(),
                        "lastCommitHash", repository.getLastCommitHash(),
                        "branchCount", repository.getBranches() != null ? repository.getBranches().size() : 0
                    );
                    
                    return ResponseEntity.ok(status);
                })
                .orElse(ResponseEntity.notFound().build());
    }
    
    @GetMapping("/search")
    public ResponseEntity<List<Repository>> searchRepositories(@RequestParam String query, 
                                                             @RequestParam(required = false) Long organizationId) {
        // Simple name-based search - could be enhanced with full-text search
        List<Repository> repositories;
        
        if (organizationId != null) {
            repositories = repositoryRepository.findByOrganizationId(organizationId)
                    .stream()
                    .filter(repo -> repo.getName().toLowerCase().contains(query.toLowerCase()))
                    .toList();
        } else {
            repositories = repositoryRepository.findAll()
                    .stream()
                    .filter(repo -> repo.getName().toLowerCase().contains(query.toLowerCase()))
                    .toList();
        }
        
        return ResponseEntity.ok(repositories);
    }
}
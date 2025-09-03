package com.docuflow.controller;

import com.docuflow.model.Organization;
import com.docuflow.repository.OrganizationRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/organizations")
@RequiredArgsConstructor
@Slf4j
public class OrganizationController {
    
    private final OrganizationRepository organizationRepository;
    
    @GetMapping
    public ResponseEntity<List<Organization>> getAllOrganizations() {
        List<Organization> organizations = organizationRepository.findAll();
        return ResponseEntity.ok(organizations);
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<Organization> getOrganization(@PathVariable Long id) {
        return organizationRepository.findByIdWithRepositories(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
    
    @PostMapping
    public ResponseEntity<Organization> createOrganization(@Valid @RequestBody Organization organization) {
        try {
            // Check if organization with same name already exists
            if (organizationRepository.existsByName(organization.getName())) {
                return ResponseEntity.status(HttpStatus.CONFLICT).build();
            }
            
            Organization savedOrganization = organizationRepository.save(organization);
            log.info("Created organization: {}", savedOrganization.getName());
            
            return ResponseEntity.status(HttpStatus.CREATED).body(savedOrganization);
            
        } catch (Exception e) {
            log.error("Error creating organization: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    @PutMapping("/{id}")
    public ResponseEntity<Organization> updateOrganization(@PathVariable Long id, @Valid @RequestBody Organization organization) {
        return organizationRepository.findById(id)
                .map(existingOrg -> {
                    existingOrg.setName(organization.getName());
                    existingOrg.setDescription(organization.getDescription());
                    
                    Organization updatedOrganization = organizationRepository.save(existingOrg);
                    log.info("Updated organization: {}", updatedOrganization.getName());
                    
                    return ResponseEntity.ok(updatedOrganization);
                })
                .orElse(ResponseEntity.notFound().build());
    }
    
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteOrganization(@PathVariable Long id) {
        if (organizationRepository.existsById(id)) {
            organizationRepository.deleteById(id);
            log.info("Deleted organization with ID: {}", id);
            return ResponseEntity.noContent().build();
        } else {
            return ResponseEntity.notFound().build();
        }
    }
    
    @GetMapping("/search")
    public ResponseEntity<List<Organization>> searchOrganizations(@RequestParam String query) {
        List<Organization> organizations = organizationRepository.findAll()
                .stream()
                .filter(org -> org.getName().toLowerCase().contains(query.toLowerCase()) ||
                              (org.getDescription() != null && org.getDescription().toLowerCase().contains(query.toLowerCase())))
                .toList();
        
        return ResponseEntity.ok(organizations);
    }
    
    @GetMapping("/{id}/stats")
    public ResponseEntity<Map<String, Object>> getOrganizationStats(@PathVariable Long id) {
        return organizationRepository.findByIdWithRepositories(id)
                .map(organization -> {
                    int repositoryCount = organization.getRepositories() != null ? organization.getRepositories().size() : 0;
                    int totalBranches = organization.getRepositories() != null ? 
                            organization.getRepositories().stream()
                                    .mapToInt(repo -> repo.getBranches() != null ? repo.getBranches().size() : 0)
                                    .sum() : 0;
                    
                    Map<String, Object> stats = Map.of(
                            "id", organization.getId(),
                            "name", organization.getName(),
                            "repositoryCount", repositoryCount,
                            "totalBranches", totalBranches,
                            "createdAt", organization.getCreatedAt()
                    );
                    
                    return ResponseEntity.ok(stats);
                })
                .orElse(ResponseEntity.notFound().build());
    }
}
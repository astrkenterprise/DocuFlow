package com.docuflow.controller;

import com.docuflow.model.Organization;
import com.docuflow.repository.OrganizationRepository;
import com.docuflow.service.ComplianceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for compliance and audit management
 */
@RestController
@RequestMapping("/compliance")
@RequiredArgsConstructor
public class ComplianceController {
    
    private final ComplianceService complianceService;
    private final OrganizationRepository organizationRepository;
    
    /**
     * Get compliance status for an organization
     */
    @GetMapping("/status/{organizationId}")
    public ResponseEntity<ComplianceService.ComplianceStatus> getComplianceStatus(
            @PathVariable Long organizationId) {
        
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new RuntimeException("Organization not found: " + organizationId));
        
        ComplianceService.ComplianceStatus status = complianceService.getComplianceStatus(organization);
        return ResponseEntity.ok(status);
    }
    
    /**
     * Validate organization compliance settings
     */
    @GetMapping("/validate/{organizationId}")
    public ResponseEntity<ComplianceService.ComplianceValidationResult> validateCompliance(
            @PathVariable Long organizationId) {
        
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new RuntimeException("Organization not found: " + organizationId));
        
        ComplianceService.ComplianceValidationResult result = complianceService.validateOrganizationCompliance(organization);
        return ResponseEntity.ok(result);
    }
    
    /**
     * Check if offline mode is required for an organization
     */
    @GetMapping("/offline-mode-required/{organizationId}")
    public ResponseEntity<Boolean> isOfflineModeRequired(@PathVariable Long organizationId) {
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new RuntimeException("Organization not found: " + organizationId));
        
        boolean offlineModeRequired = complianceService.isOfflineModeRequired(organization);
        return ResponseEntity.ok(offlineModeRequired);
    }
    
    /**
     * Check if AI processing is allowed for an organization
     */
    @GetMapping("/ai-processing-allowed/{organizationId}")
    public ResponseEntity<Boolean> isAiProcessingAllowed(@PathVariable Long organizationId) {
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new RuntimeException("Organization not found: " + organizationId));
        
        boolean aiProcessingAllowed = complianceService.isAiProcessingAllowed(organization);
        return ResponseEntity.ok(aiProcessingAllowed);
    }
    
    /**
     * Log a compliance audit event
     */
    @PostMapping("/audit")
    public ResponseEntity<Void> auditLog(
            @RequestParam String organizationName,
            @RequestParam String action,
            @RequestParam String details) {
        
        complianceService.auditLog(organizationName, action, details);
        return ResponseEntity.ok().build();
    }
}
package com.docuflow.service;

import com.docuflow.config.ComplianceConfig;
import com.docuflow.model.CodeFile;
import com.docuflow.model.Organization;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Service for managing compliance and audit requirements
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ComplianceService {
    
    private final ComplianceConfig complianceConfig;

    /**
     * Check if offline mode is required for the given organization
     */
    public boolean isOfflineModeRequired(Organization organization) {
        return complianceConfig.isOfflineModeRequired() || 
               complianceConfig.isMandatoryOfflineModeForOrg(organization.getId());
    }
    
    /**
     * Check if AI processing is allowed for the given organization
     */
    public boolean isAiProcessingAllowed(Organization organization) {
        if (isOfflineModeRequired(organization)) {
            return false;
        }
        return complianceConfig.isAiProcessingAllowed();
    }
    
    /**
     * Filter code files based on compliance settings
     */
    public List<CodeFile> filterFilesForCompliance(List<CodeFile> codeFiles) {
        return codeFiles.stream()
                .filter(file -> complianceConfig.shouldProcessFile(file.getContent().length()))
                .limit(complianceConfig.getMaxFilesPerRepo())
                .collect(Collectors.toList());
    }
    
    /**
     * Log compliance audit event
     */
    public void auditLog(String organizationName, String action, String details) {
        if (!complianceConfig.isAuditMode()) {
            return;
        }
        
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        String logEntry = String.format("[%s] ORG:%s ACTION:%s DETAILS:%s%n", 
                timestamp, organizationName, action, details);
        
        try (FileWriter writer = new FileWriter(complianceConfig.getAuditLogPath(), true)) {
            writer.write(logEntry);
            writer.flush();
        } catch (IOException e) {
            log.error("Failed to write audit log: {}", e.getMessage());
        }
    }
    
    /**
     * Get compliance mode status information
     */
    public ComplianceStatus getComplianceStatus(Organization organization) {
        return ComplianceStatus.builder()
                .offlineModeEnabled(isOfflineModeRequired(organization))
                .aiProcessingAllowed(isAiProcessingAllowed(organization))
                .auditModeEnabled(complianceConfig.isAuditMode())
                .dataRetentionEnabled(complianceConfig.isDataRetentionEnabled())
                .encryptionEnabled(complianceConfig.isEncryptionEnabled())
                .maxFileSize(complianceConfig.getMaxFileSizeBytes())
                .maxFilesPerRepo(complianceConfig.getMaxFilesPerRepo())
                .complianceMessage(complianceConfig.getComplianceModeMessage())
                .offlineDiagramsEnabled(complianceConfig.isOfflineDiagramsEnabled())
                .templateDocumentationEnabled(complianceConfig.isTemplateDocumentationEnabled())
                .localAnalysisEnabled(complianceConfig.isLocalAnalysisEnabled())
                .build();
    }
    
    /**
     * Check if data retention cleanup is needed
     */
    public boolean isDataRetentionCleanupNeeded() {
        return complianceConfig.isDataRetentionEnabled();
    }
    
    /**
     * Get data retention days
     */
    public int getDataRetentionDays() {
        return complianceConfig.getDataRetentionDays();
    }
    
    /**
     * Validate organization compliance settings
     */
    public ComplianceValidationResult validateOrganizationCompliance(Organization organization) {
        ComplianceValidationResult.ComplianceValidationResultBuilder builder = ComplianceValidationResult.builder()
                .organizationId(organization.getId())
                .organizationName(organization.getName())
                .valid(true);
        
        // Check if mandatory offline mode is enforced
        String complianceCheck = "COMPLIANCE_CHECK";
        if (complianceConfig.isMandatoryOfflineModeForOrg(organization.getId())) {
            builder.mandatoryOfflineMode(true);
            auditLog(organization.getName(), complianceCheck, "Mandatory offline mode enforced");
        }
        
        // Validate encryption requirements
        if (complianceConfig.isEncryptionEnabled()) {
            builder.encryptionRequired(true);
            auditLog(organization.getName(), complianceCheck, "Encryption required");
        }
        
        // Validate audit requirements
        if (complianceConfig.isAuditMode()) {
            builder.auditRequired(true);
            auditLog(organization.getName(), complianceCheck, "Audit mode enabled");
        }
        
        return builder.build();
    }
    
    // DTOs for compliance status
    @Builder
    @Data
    public static class ComplianceStatus {
        private boolean offlineModeEnabled;
        private boolean aiProcessingAllowed;
        private boolean auditModeEnabled;
        private boolean dataRetentionEnabled;
        private boolean encryptionEnabled;
        private long maxFileSize;
        private int maxFilesPerRepo;
        private String complianceMessage;
        private boolean offlineDiagramsEnabled;
        private boolean templateDocumentationEnabled;
        private boolean localAnalysisEnabled;
    }

    @Builder
    @Data
    public static class ComplianceValidationResult {
        private Long organizationId;
        private String organizationName;
        private boolean valid;
        private boolean mandatoryOfflineMode;
        private boolean encryptionRequired;
        private boolean auditRequired;
    }
}
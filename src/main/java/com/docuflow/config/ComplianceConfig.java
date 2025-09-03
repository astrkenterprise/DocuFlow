package com.docuflow.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration properties for compliance and offline mode settings
 */
@Configuration
@ConfigurationProperties(prefix = "docuflow.compliance")
@Data
public class ComplianceConfig {
    
    /**
     * Enable offline mode for compliance environments
     * When true, code is not sent to external AI services
     */
    private boolean offlineMode = false;
    
    /**
     * Allow AI-powered features when offline mode is disabled
     */
    private boolean aiEnabled = true;
    
    /**
     * Maximum file size (in bytes) to process in offline mode
     * Large files may be skipped to improve performance
     */
    private long maxFileSizeBytes = 1024 * 1024; // 1MB
    
    /**
     * Maximum number of files to process per repository in offline mode
     */
    private int maxFilesPerRepo = 1000;
    
    /**
     * Enable diagram generation in offline mode
     */
    private boolean offlineDiagramsEnabled = true;
    
    /**
     * Enable template-based documentation in offline mode
     */
    private boolean templateDocumentationEnabled = true;
    
    /**
     * Enable local code analysis (complexity, structure, etc.)
     */
    private boolean localAnalysisEnabled = true;
    
    /**
     * Audit mode - log all operations for compliance tracking
     */
    private boolean auditMode = false;
    
    /**
     * Audit log file path (when audit mode is enabled)
     */
    private String auditLogPath = "/var/log/docuflow/audit.log";
    
    /**
     * Enable data retention policies
     */
    private boolean dataRetentionEnabled = false;
    
    /**
     * Data retention period in days
     */
    private int dataRetentionDays = 90;
    
    /**
     * Enable encryption of stored documentation
     */
    private boolean encryptionEnabled = false;
    
    /**
     * Compliance mode display message for users
     */
    private String complianceModeMessage = "Running in compliance mode - code is processed locally without external AI services";
    
    /**
     * Organizations that must use offline mode (comma-separated list of org IDs)
     */
    private String mandatoryOfflineModeOrgs = "";
    
    public boolean isOfflineModeRequired() {
        return offlineMode;
    }
    
    public boolean isAiProcessingAllowed() {
        return !offlineMode && aiEnabled;
    }
    
    public boolean shouldProcessFile(long fileSizeBytes) {
        return fileSizeBytes <= maxFileSizeBytes;
    }
    
    public boolean isMandatoryOfflineModeForOrg(Long organizationId) {
        if (mandatoryOfflineModeOrgs == null || mandatoryOfflineModeOrgs.trim().isEmpty()) {
            return false;
        }
        
        String[] orgIds = mandatoryOfflineModeOrgs.split(",");
        for (String orgId : orgIds) {
            if (orgId.trim().equals(organizationId.toString())) {
                return true;
            }
        }
        return false;
    }
}
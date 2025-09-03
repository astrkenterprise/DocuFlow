package com.docuflow.connector;

import com.docuflow.model.Documentation;
import com.docuflow.model.Diagram;

import java.util.Map;

/**
 * Base interface for all documentation connectors
 * Allows publishing documentation to various external platforms
 */
public interface DocumentationConnector {
    
    /**
     * Get the connector type identifier
     */
    ConnectorType getType();
    
    /**
     * Get the display name for this connector
     */
    String getDisplayName();
    
    /**
     * Test the connection with the configured credentials
     */
    boolean testConnection(Map<String, String> config);
    
    /**
     * Publish documentation to the external platform
     * @param documentation The generated documentation
     * @param config Connector-specific configuration
     * @return The external ID or URL of the published document
     */
    String publishDocumentation(Documentation documentation, Map<String, String> config);
    
    /**
     * Update existing documentation on the external platform
     * @param documentation The updated documentation
     * @param externalId The ID from previous publish operation
     * @param config Connector-specific configuration
     * @return The external ID or URL of the updated document
     */
    String updateDocumentation(Documentation documentation, String externalId, Map<String, String> config);
    
    /**
     * Publish diagram to the external platform
     * @param diagram The generated diagram
     * @param config Connector-specific configuration
     * @return The external ID or URL of the published diagram
     */
    String publishDiagram(Diagram diagram, Map<String, String> config);
    
    /**
     * Delete documentation from the external platform
     * @param externalId The ID from previous publish operation
     * @param config Connector-specific configuration
     */
    void deleteDocumentation(String externalId, Map<String, String> config);
    
    /**
     * Get required configuration parameters for this connector
     * @return Map of parameter name to description
     */
    Map<String, String> getRequiredConfig();
    
    /**
     * Check if the connector supports the given content type
     */
    boolean supportsContentType(ContentType contentType);
    
    enum ConnectorType {
        CONFLUENCE,
        NOTION,
        SHAREPOINT,
        GITBOOK,
        BOOKSTACK,
        OUTLINE,
        SLAB,
        CODA
    }
    
    enum ContentType {
        DOCUMENTATION,
        DIAGRAM,
        ARCHITECTURE_DIAGRAM,
        CLASS_DIAGRAM,
        ER_DIAGRAM
    }
}
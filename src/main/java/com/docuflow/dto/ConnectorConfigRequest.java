package com.docuflow.dto;

import com.docuflow.connector.DocumentationConnector;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.Map;

@Data
public class ConnectorConfigRequest {
    
    @NotNull(message = "Organization ID is required")
    private Long organizationId;
    
    @NotNull(message = "Connector type is required")
    private DocumentationConnector.ConnectorType connectorType;
    
    @NotBlank(message = "Configuration name is required")
    private String configName;
    
    private String description;
    
    @NotNull(message = "Configuration data is required")
    private Map<String, String> configData;
    
    private boolean isDefault = false;
}
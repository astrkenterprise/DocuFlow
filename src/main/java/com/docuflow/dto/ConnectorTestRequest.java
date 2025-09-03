package com.docuflow.dto;

import com.docuflow.connector.DocumentationConnector;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.Map;

@Data
public class ConnectorTestRequest {
    
    @NotNull(message = "Connector type is required")
    private DocumentationConnector.ConnectorType connectorType;
    
    @NotNull(message = "Configuration data is required")
    private Map<String, String> configData;
}
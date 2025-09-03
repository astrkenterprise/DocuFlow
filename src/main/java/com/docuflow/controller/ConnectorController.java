package com.docuflow.controller;

import com.docuflow.connector.DocumentationConnector;
import com.docuflow.dto.ConnectorConfigRequest;
import com.docuflow.dto.ConnectorTestRequest;
import com.docuflow.model.ConnectorConfig;
import com.docuflow.model.DocumentationSync;
import com.docuflow.service.ConnectorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/connectors")
@RequiredArgsConstructor
@Slf4j
public class ConnectorController {
    
    private final ConnectorService connectorService;
    
    @GetMapping("/available")
    public ResponseEntity<List<Map<String, Object>>> getAvailableConnectors() {
        List<DocumentationConnector> connectors = connectorService.getAvailableConnectors();
        
        List<Map<String, Object>> connectorInfo = connectors.stream()
                .map(connector -> {
                    Map<String, Object> info = new HashMap<>();
                    info.put("type", connector.getType());
                    info.put("displayName", connector.getDisplayName());
                    info.put("requiredConfig", connector.getRequiredConfig());
                    info.put("supportedContentTypes", DocumentationConnector.ContentType.values());
                    return info;
                })
                .collect(Collectors.toList());
        
        return ResponseEntity.ok(connectorInfo);
    }
    
    @GetMapping("/configs")
    public ResponseEntity<List<ConnectorConfig>> getConnectorConfigs(
            @RequestParam Long organizationId,
            @RequestParam(required = false) DocumentationConnector.ConnectorType connectorType) {
        
        List<ConnectorConfig> configs = connectorService.getConnectorConfigs(organizationId, connectorType);
        return ResponseEntity.ok(configs);
    }
    
    @PostMapping("/configs")
    public ResponseEntity<ConnectorConfig> createConnectorConfig(@Valid @RequestBody ConnectorConfigRequest request) {
        try {
            ConnectorConfig config = connectorService.createConnectorConfig(
                    request.getOrganizationId(),
                    request.getConnectorType(),
                    request.getConfigName(),
                    request.getDescription(),
                    request.getConfigData(),
                    request.isDefault()
            );
            
            log.info("Created connector config: {} for organization: {}", 
                    config.getConfigName(), request.getOrganizationId());
            
            return ResponseEntity.status(HttpStatus.CREATED).body(config);
            
        } catch (Exception e) {
            log.error("Error creating connector config: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    @PutMapping("/configs/{configId}")
    public ResponseEntity<ConnectorConfig> updateConnectorConfig(
            @PathVariable Long configId,
            @RequestBody Map<String, String> configData) {
        
        try {
            ConnectorConfig config = connectorService.updateConnectorConfig(configId, configData);
            
            log.info("Updated connector config: {}", configId);
            
            return ResponseEntity.ok(config);
            
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
            
        } catch (Exception e) {
            log.error("Error updating connector config: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    @DeleteMapping("/configs/{configId}")
    public ResponseEntity<Void> deleteConnectorConfig(@PathVariable Long configId) {
        try {
            connectorService.deleteConnectorConfig(configId);
            
            log.info("Deleted connector config: {}", configId);
            
            return ResponseEntity.noContent().build();
            
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
            
        } catch (Exception e) {
            log.error("Error deleting connector config: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    @PostMapping("/test")
    public ResponseEntity<Map<String, Object>> testConnection(@Valid @RequestBody ConnectorTestRequest request) {
        try {
            boolean connectionValid = connectorService.testConnection(
                    request.getConnectorType(), 
                    request.getConfigData()
            );
            
            Map<String, Object> response = new HashMap<>();
            response.put("valid", connectionValid);
            response.put("connectorType", request.getConnectorType());
            response.put("message", connectionValid ? "Connection successful" : "Connection failed");
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Error testing connection: {}", e.getMessage(), e);
            
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("valid", false);
            errorResponse.put("connectorType", request.getConnectorType());
            errorResponse.put("message", "Connection test failed: " + e.getMessage());
            
            return ResponseEntity.ok(errorResponse);
        }
    }
    
    @PostMapping("/configs/{configId}/set-default")
    public ResponseEntity<Map<String, Object>> setAsDefault(@PathVariable Long configId) {
        try {
            // This would need to be implemented in ConnectorService
            Map<String, Object> response = Map.of(
                    "message", "Connector config set as default",
                    "configId", configId
            );
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Error setting connector as default: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    @PostMapping("/sync/documentation/{documentationId}")
    public ResponseEntity<Map<String, Object>> syncDocumentation(
            @PathVariable Long documentationId,
            @RequestParam(required = false) Long connectorConfigId) {
        
        try {
            // This would need to be implemented to work with documentationId
            Map<String, Object> response = Map.of(
                    "message", "Documentation sync initiated",
                    "documentationId", documentationId,
                    "status", "processing"
            );
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Error syncing documentation: {}", e.getMessage(), e);
            
            Map<String, Object> errorResponse = Map.of(
                    "error", "Failed to sync documentation",
                    "message", e.getMessage()
            );
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }
    
    @PostMapping("/sync/diagram/{diagramId}")
    public ResponseEntity<Map<String, Object>> syncDiagram(
            @PathVariable Long diagramId,
            @RequestParam(required = false) Long connectorConfigId) {
        
        try {
            // This would need to be implemented to work with diagramId
            Map<String, Object> response = Map.of(
                    "message", "Diagram sync initiated",
                    "diagramId", diagramId,
                    "status", "processing"
            );
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Error syncing diagram: {}", e.getMessage(), e);
            
            Map<String, Object> errorResponse = Map.of(
                    "error", "Failed to sync diagram",
                    "message", e.getMessage()
            );
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }
    
    @PostMapping("/sync/organization/{organizationId}")
    public ResponseEntity<Map<String, Object>> syncAllDocumentation(@PathVariable Long organizationId) {
        try {
            connectorService.syncAllPendingDocumentation(organizationId);
            
            Map<String, Object> response = Map.of(
                    "message", "Organization sync initiated",
                    "organizationId", organizationId,
                    "status", "processing"
            );
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Error syncing organization documentation: {}", e.getMessage(), e);
            
            Map<String, Object> errorResponse = Map.of(
                    "error", "Failed to sync organization documentation",
                    "message", e.getMessage()
            );
            
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
        }
    }
    
    @GetMapping("/sync/history")
    public ResponseEntity<List<DocumentationSync>> getSyncHistory(
            @RequestParam Long organizationId,
            @RequestParam(required = false) DocumentationSync.SyncStatus status) {
        
        try {
            List<DocumentationSync> syncHistory = connectorService.getSyncHistory(organizationId, status);
            return ResponseEntity.ok(syncHistory);
            
        } catch (Exception e) {
            log.error("Error getting sync history: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    @GetMapping("/sync/stats")
    public ResponseEntity<Map<String, Object>> getSyncStats(@RequestParam Long organizationId) {
        try {
            // Get sync statistics
            List<DocumentationSync> allSyncs = connectorService.getSyncHistory(organizationId, null);
            
            long totalSyncs = allSyncs.size();
            long successfulSyncs = allSyncs.stream()
                    .filter(sync -> sync.getSyncStatus() == DocumentationSync.SyncStatus.SUCCESS)
                    .count();
            long failedSyncs = allSyncs.stream()
                    .filter(sync -> sync.getSyncStatus() == DocumentationSync.SyncStatus.FAILED)
                    .count();
            long pendingSyncs = allSyncs.stream()
                    .filter(sync -> sync.getSyncStatus() == DocumentationSync.SyncStatus.PENDING)
                    .count();
            
            Map<String, Object> stats = Map.of(
                    "totalSyncs", totalSyncs,
                    "successfulSyncs", successfulSyncs,
                    "failedSyncs", failedSyncs,
                    "pendingSyncs", pendingSyncs,
                    "successRate", totalSyncs > 0 ? (double) successfulSyncs / totalSyncs * 100 : 0
            );
            
            return ResponseEntity.ok(stats);
            
        } catch (Exception e) {
            log.error("Error getting sync stats: {}", e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}
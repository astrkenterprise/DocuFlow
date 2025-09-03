package com.docuflow.service;

import com.docuflow.connector.DocumentationConnector;
import com.docuflow.model.ConnectorConfig;
import com.docuflow.model.Documentation;
import com.docuflow.model.DocumentationSync;
import com.docuflow.model.Diagram;
import com.docuflow.repository.ConnectorConfigRepository;
import com.docuflow.repository.DocumentationSyncRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
@Slf4j
public class ConnectorService {
    
    private final List<DocumentationConnector> connectors;
    private final ConnectorConfigRepository connectorConfigRepository;
    private final DocumentationSyncRepository documentationSyncRepository;
    private final ObjectMapper objectMapper;
    
    public List<DocumentationConnector> getAvailableConnectors() {
        return connectors;
    }
    
    public DocumentationConnector getConnector(DocumentationConnector.ConnectorType type) {
        return connectors.stream()
                .filter(connector -> connector.getType() == type)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Connector not found: " + type));
    }
    
    @Transactional
    public ConnectorConfig createConnectorConfig(Long organizationId, 
                                               DocumentationConnector.ConnectorType connectorType,
                                               String configName,
                                               String description,
                                               Map<String, String> configData,
                                               boolean isDefault) {
        
        // If this is being set as default, unset other defaults for the same organization and connector type
        if (isDefault) {
            List<ConnectorConfig> existingDefaults = connectorConfigRepository
                    .findByOrganizationIdAndConnectorTypeAndIsDefaultTrue(organizationId, connectorType);
            
            for (ConnectorConfig existingDefault : existingDefaults) {
                existingDefault.setIsDefault(false);
                connectorConfigRepository.save(existingDefault);
            }
        }
        
        ConnectorConfig config = new ConnectorConfig();
        config.setOrganization(new com.docuflow.model.Organization());
        config.getOrganization().setId(organizationId);
        config.setConnectorType(connectorType);
        config.setConfigName(configName);
        config.setDescription(description);
        config.setIsDefault(isDefault);
        config.setIsActive(true);
        
        try {
            config.setConfigData(objectMapper.writeValueAsString(configData));
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize config data", e);
        }
        
        // Test the connection
        DocumentationConnector connector = getConnector(connectorType);
        boolean connectionValid = connector.testConnection(configData);
        
        if (connectionValid) {
            config.setSyncStatus(ConnectorConfig.SyncStatus.SUCCESS);
        } else {
            config.setSyncStatus(ConnectorConfig.SyncStatus.FAILED);
            config.setErrorMessage("Connection test failed");
        }
        
        return connectorConfigRepository.save(config);
    }
    
    @Transactional
    public ConnectorConfig updateConnectorConfig(Long configId, Map<String, String> configData) {
        ConnectorConfig config = connectorConfigRepository.findById(configId)
                .orElseThrow(() -> new IllegalArgumentException("Connector config not found: " + configId));
        
        try {
            config.setConfigData(objectMapper.writeValueAsString(configData));
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize config data", e);
        }
        
        // Test the updated connection
        DocumentationConnector connector = getConnector(config.getConnectorType());
        boolean connectionValid = connector.testConnection(configData);
        
        if (connectionValid) {
            config.setSyncStatus(ConnectorConfig.SyncStatus.SUCCESS);
            config.setErrorMessage(null);
        } else {
            config.setSyncStatus(ConnectorConfig.SyncStatus.FAILED);
            config.setErrorMessage("Connection test failed");
        }
        
        config.setLastSyncAt(LocalDateTime.now());
        
        return connectorConfigRepository.save(config);
    }
    
    @Transactional(readOnly = true)
    public List<ConnectorConfig> getConnectorConfigs(Long organizationId, 
                                                    DocumentationConnector.ConnectorType connectorType) {
        if (connectorType != null) {
            return connectorConfigRepository.findByOrganizationIdAndConnectorType(organizationId, connectorType);
        } else {
            return connectorConfigRepository.findByOrganizationId(organizationId);
        }
    }
    
    @Transactional(readOnly = true)
    public ConnectorConfig getDefaultConnectorConfig(Long organizationId, 
                                                    DocumentationConnector.ConnectorType connectorType) {
        return connectorConfigRepository
                .findByOrganizationIdAndConnectorTypeAndIsDefaultTrueAndIsActiveTrue(organizationId, connectorType)
                .stream()
                .findFirst()
                .orElse(null);
    }
    
    @Async
    @Transactional
    public CompletableFuture<Void> syncDocumentation(Documentation documentation, Long connectorConfigId) {
        ConnectorConfig config = connectorConfigRepository.findById(connectorConfigId)
                .orElseThrow(() -> new IllegalArgumentException("Connector config not found: " + connectorConfigId));
        
        if (!config.getIsActive()) {
            log.warn("Connector config is inactive: {}", connectorConfigId);
            return CompletableFuture.completedFuture(null);
        }
        
        // Check if documentation is already synced to this connector
        DocumentationSync existingSync = documentationSyncRepository
                .findByDocumentationAndConnectorConfig(documentation, config)
                .orElse(null);
        
        try {
            DocumentationConnector connector = getConnector(config.getConnectorType());
            Map<String, String> configData = parseConfigData(config.getConfigData());
            
            String externalId;
            DocumentationSync.SyncType syncType;
            
            if (existingSync == null) {
                // Create new sync record
                existingSync = new DocumentationSync();
                existingSync.setDocumentation(documentation);
                existingSync.setConnectorConfig(config);
                existingSync.setSyncType(DocumentationSync.SyncType.CREATE);
                existingSync.setSyncStatus(DocumentationSync.SyncStatus.SYNCING);
                existingSync = documentationSyncRepository.save(existingSync);
                
                // Publish to external platform
                externalId = connector.publishDocumentation(documentation, configData);
                syncType = DocumentationSync.SyncType.CREATE;
            } else {
                // Update existing
                existingSync.setSyncType(DocumentationSync.SyncType.UPDATE);
                existingSync.setSyncStatus(DocumentationSync.SyncStatus.SYNCING);
                existingSync.setRetryCount(0);
                existingSync = documentationSyncRepository.save(existingSync);
                
                // Update in external platform
                externalId = connector.updateDocumentation(documentation, existingSync.getExternalId(), configData);
                syncType = DocumentationSync.SyncType.UPDATE;
            }
            
            // Update sync record with success
            existingSync.setExternalId(externalId);
            existingSync.setExternalUrl(generateExternalUrl(config, externalId));
            existingSync.setSyncStatus(DocumentationSync.SyncStatus.SUCCESS);
            existingSync.setLastSyncAttempt(LocalDateTime.now());
            existingSync.setErrorMessage(null);
            
            documentationSyncRepository.save(existingSync);
            
            log.info("Successfully synced documentation {} to {} ({})", 
                    documentation.getId(), config.getConnectorType(), syncType);
            
        } catch (Exception e) {
            log.error("Failed to sync documentation {} to connector {}: {}", 
                    documentation.getId(), connectorConfigId, e.getMessage(), e);
            
            // Update sync record with failure
            if (existingSync != null) {
                existingSync.setSyncStatus(DocumentationSync.SyncStatus.FAILED);
                existingSync.setErrorMessage(e.getMessage());
                existingSync.setRetryCount(existingSync.getRetryCount() + 1);
                existingSync.setLastSyncAttempt(LocalDateTime.now());
                
                // Schedule retry if not too many attempts
                if (existingSync.getRetryCount() < 3) {
                    existingSync.setSyncStatus(DocumentationSync.SyncStatus.RETRY);
                    existingSync.setNextRetryAt(LocalDateTime.now().plusMinutes(30)); // Retry in 30 minutes
                }
                
                documentationSyncRepository.save(existingSync);
            }
        }
        
        return CompletableFuture.completedFuture(null);
    }
    
    @Async
    @Transactional
    public CompletableFuture<Void> syncDiagram(Diagram diagram, Long connectorConfigId) {
        ConnectorConfig config = connectorConfigRepository.findById(connectorConfigId)
                .orElseThrow(() -> new IllegalArgumentException("Connector config not found: " + connectorConfigId));
        
        if (!config.getIsActive()) {
            log.warn("Connector config is inactive: {}", connectorConfigId);
            return CompletableFuture.completedFuture(null);
        }
        
        DocumentationSync existingSync = documentationSyncRepository
                .findByDiagramAndConnectorConfig(diagram, config)
                .orElse(null);
        
        try {
            DocumentationConnector connector = getConnector(config.getConnectorType());
            Map<String, String> configData = parseConfigData(config.getConfigData());
            
            String externalId;
            
            if (existingSync == null) {
                existingSync = new DocumentationSync();
                existingSync.setDiagram(diagram);
                existingSync.setConnectorConfig(config);
                existingSync.setSyncType(DocumentationSync.SyncType.CREATE);
                existingSync.setSyncStatus(DocumentationSync.SyncStatus.SYNCING);
                existingSync = documentationSyncRepository.save(existingSync);
                
                externalId = connector.publishDiagram(diagram, configData);
            } else {
                existingSync.setSyncStatus(DocumentationSync.SyncStatus.SYNCING);
                existingSync = documentationSyncRepository.save(existingSync);
                
                // For diagrams, we typically recreate rather than update
                externalId = connector.publishDiagram(diagram, configData);
            }
            
            existingSync.setExternalId(externalId);
            existingSync.setExternalUrl(generateExternalUrl(config, externalId));
            existingSync.setSyncStatus(DocumentationSync.SyncStatus.SUCCESS);
            existingSync.setLastSyncAttempt(LocalDateTime.now());
            existingSync.setErrorMessage(null);
            
            documentationSyncRepository.save(existingSync);
            
            log.info("Successfully synced diagram {} to {}", diagram.getId(), config.getConnectorType());
            
        } catch (Exception e) {
            log.error("Failed to sync diagram {} to connector {}: {}", 
                    diagram.getId(), connectorConfigId, e.getMessage(), e);
            
            if (existingSync != null) {
                existingSync.setSyncStatus(DocumentationSync.SyncStatus.FAILED);
                existingSync.setErrorMessage(e.getMessage());
                existingSync.setRetryCount(existingSync.getRetryCount() + 1);
                existingSync.setLastSyncAttempt(LocalDateTime.now());
                
                if (existingSync.getRetryCount() < 3) {
                    existingSync.setSyncStatus(DocumentationSync.SyncStatus.RETRY);
                    existingSync.setNextRetryAt(LocalDateTime.now().plusMinutes(30));
                }
                
                documentationSyncRepository.save(existingSync);
            }
        }
        
        return CompletableFuture.completedFuture(null);
    }
    
    @Transactional
    public void syncAllPendingDocumentation(Long organizationId) {
        List<ConnectorConfig> activeConfigs = connectorConfigRepository
                .findByOrganizationIdAndIsActiveTrue(organizationId);
        
        List<DocumentationSync> pendingSyncs = documentationSyncRepository
                .findBySyncStatusIn(List.of(DocumentationSync.SyncStatus.PENDING, DocumentationSync.SyncStatus.RETRY));
        
        for (DocumentationSync sync : pendingSyncs) {
            if (sync.getNextRetryAt() != null && sync.getNextRetryAt().isAfter(LocalDateTime.now())) {
                continue; // Not yet time to retry
            }
            
            if (sync.getDocumentation() != null) {
                syncDocumentation(sync.getDocumentation(), sync.getConnectorConfig().getId());
            } else if (sync.getDiagram() != null) {
                syncDiagram(sync.getDiagram(), sync.getConnectorConfig().getId());
            }
        }
    }
    
    @Transactional
    public void deleteConnectorConfig(Long configId) {
        ConnectorConfig config = connectorConfigRepository.findById(configId)
                .orElseThrow(() -> new IllegalArgumentException("Connector config not found: " + configId));
        
        // Delete all associated sync records
        List<DocumentationSync> syncs = documentationSyncRepository.findByConnectorConfig(config);
        documentationSyncRepository.deleteAll(syncs);
        
        // Delete the config
        connectorConfigRepository.delete(config);
        
        log.info("Deleted connector config: {}", configId);
    }
    
    @Transactional(readOnly = true)
    public List<DocumentationSync> getSyncHistory(Long organizationId, 
                                                 DocumentationSync.SyncStatus status) {
        if (status != null) {
            return documentationSyncRepository.findByConnectorConfigOrganizationIdAndSyncStatus(organizationId, status);
        } else {
            return documentationSyncRepository.findByConnectorConfigOrganizationId(organizationId);
        }
    }
    
    public boolean testConnection(DocumentationConnector.ConnectorType connectorType, 
                                Map<String, String> configData) {
        DocumentationConnector connector = getConnector(connectorType);
        return connector.testConnection(configData);
    }

    private Map<String, String> parseConfigData(String configDataJson) {
        try {
            return objectMapper.readValue(configDataJson, new TypeReference<Map<String, String>>() {});
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse config data", e);
        }
    }
    
    private String generateExternalUrl(ConnectorConfig config, String externalId) {
        // Generate user-friendly URL based on connector type
        try {
            Map<String, String> configData = parseConfigData(config.getConfigData());
            
            return switch (config.getConnectorType()) {
                case CONFLUENCE -> configData.get("baseUrl") + "/pages/viewpage.action?pageId=" + externalId;
                case NOTION -> "https://notion.so/" + externalId.replace("-", "");
                case SHAREPOINT -> configData.get("siteUrl") + externalId;
                default -> externalId;
            };
        } catch (Exception e) {
            return externalId;
        }
    }
}
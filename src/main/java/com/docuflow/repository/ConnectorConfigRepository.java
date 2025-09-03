package com.docuflow.repository;

import com.docuflow.connector.DocumentationConnector;
import com.docuflow.model.ConnectorConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ConnectorConfigRepository extends JpaRepository<ConnectorConfig, Long> {
    
    List<ConnectorConfig> findByOrganizationId(Long organizationId);
    
    List<ConnectorConfig> findByOrganizationIdAndConnectorType(Long organizationId, 
                                                              DocumentationConnector.ConnectorType connectorType);
    
    List<ConnectorConfig> findByOrganizationIdAndIsActiveTrue(Long organizationId);
    
    List<ConnectorConfig> findByOrganizationIdAndConnectorTypeAndIsDefaultTrue(Long organizationId,
                                                                              DocumentationConnector.ConnectorType connectorType);
    
    List<ConnectorConfig> findByOrganizationIdAndConnectorTypeAndIsDefaultTrueAndIsActiveTrue(Long organizationId,
                                                                                             DocumentationConnector.ConnectorType connectorType);
    
    Optional<ConnectorConfig> findByOrganizationIdAndConfigName(Long organizationId, String configName);
    
    List<ConnectorConfig> findBySyncStatus(ConnectorConfig.SyncStatus syncStatus);
    
    boolean existsByOrganizationIdAndConfigName(Long organizationId, String configName);
}
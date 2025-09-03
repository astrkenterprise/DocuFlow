package com.docuflow.repository;

import com.docuflow.model.ConnectorConfig;
import com.docuflow.model.Documentation;
import com.docuflow.model.DocumentationSync;
import com.docuflow.model.Diagram;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface DocumentationSyncRepository extends JpaRepository<DocumentationSync, Long> {
    
    Optional<DocumentationSync> findByDocumentationAndConnectorConfig(Documentation documentation, ConnectorConfig connectorConfig);
    
    Optional<DocumentationSync> findByDiagramAndConnectorConfig(Diagram diagram, ConnectorConfig connectorConfig);
    
    List<DocumentationSync> findByConnectorConfig(ConnectorConfig connectorConfig);
    
    List<DocumentationSync> findByConnectorConfigOrganizationId(Long organizationId);
    
    List<DocumentationSync> findByConnectorConfigOrganizationIdAndSyncStatus(Long organizationId, DocumentationSync.SyncStatus syncStatus);
    
    List<DocumentationSync> findBySyncStatus(DocumentationSync.SyncStatus syncStatus);
    
    List<DocumentationSync> findBySyncStatusIn(List<DocumentationSync.SyncStatus> syncStatuses);
    
    List<DocumentationSync> findByNextRetryAtBefore(LocalDateTime dateTime);
    
    @Query("SELECT ds FROM DocumentationSync ds WHERE ds.connectorConfig.organization.id = :organizationId " +
           "AND ds.syncStatus = :syncStatus ORDER BY ds.lastSyncAttempt DESC")
    List<DocumentationSync> findByOrganizationIdAndSyncStatusOrderByLastSyncAttemptDesc(@Param("organizationId") Long organizationId,
                                                                                        @Param("syncStatus") DocumentationSync.SyncStatus syncStatus);
    
    @Query("SELECT ds FROM DocumentationSync ds WHERE ds.connectorConfig.organization.id = :organizationId " +
           "ORDER BY ds.createdAt DESC")
    List<DocumentationSync> findByOrganizationIdOrderByCreatedAtDesc(@Param("organizationId") Long organizationId);
    
    long countByConnectorConfigOrganizationIdAndSyncStatus(Long organizationId, DocumentationSync.SyncStatus syncStatus);
}
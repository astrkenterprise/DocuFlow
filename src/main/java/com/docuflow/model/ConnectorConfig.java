package com.docuflow.model;

import com.docuflow.connector.DocumentationConnector;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "connector_configs")
@EntityListeners(AuditingEntityListener.class)
@EqualsAndHashCode(callSuper = false)
public class ConnectorConfig {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    
    @NotNull(message = "Connector type is required")
    @Enumerated(EnumType.STRING)
    @Column(name = "connector_type", nullable = false)
    private DocumentationConnector.ConnectorType connectorType;
    
    @NotBlank(message = "Configuration name is required")
    @Column(name = "config_name", nullable = false)
    private String configName;
    
    @Column(columnDefinition = "TEXT")
    private String description;
    
    @Column(name = "config_data", columnDefinition = "TEXT")
    private String configData; // JSON string containing connector-specific config
    
    @Column(name = "is_active")
    private Boolean isActive = true;
    
    @Column(name = "is_default")
    private Boolean isDefault = false;
    
    @Column(name = "last_sync_at")
    private LocalDateTime lastSyncAt;
    
    @Column(name = "sync_status")
    @Enumerated(EnumType.STRING)
    private SyncStatus syncStatus = SyncStatus.PENDING;
    
    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;
    
    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    
    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    public enum SyncStatus {
        PENDING, SYNCING, SUCCESS, FAILED
    }
}
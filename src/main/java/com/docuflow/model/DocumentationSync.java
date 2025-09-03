package com.docuflow.model;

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
@Table(name = "documentation_syncs")
@EntityListeners(AuditingEntityListener.class)
@EqualsAndHashCode(callSuper = false)
public class DocumentationSync {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "documentation_id")
    private Documentation documentation;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "diagram_id")
    private Diagram diagram;
    
    @NotNull(message = "Connector config is required")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "connector_config_id", nullable = false)
    private ConnectorConfig connectorConfig;
    
    @Column(name = "external_id")
    private String externalId; // ID or URL in the external system
    
    @Column(name = "external_url")
    private String externalUrl; // Direct URL to the published content
    
    @NotNull(message = "Sync status is required")
    @Enumerated(EnumType.STRING)
    @Column(name = "sync_status", nullable = false)
    private SyncStatus syncStatus = SyncStatus.PENDING;
    
    @Column(name = "sync_type")
    @Enumerated(EnumType.STRING)
    private SyncType syncType = SyncType.CREATE;
    
    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;
    
    @Column(name = "retry_count")
    private Integer retryCount = 0;
    
    @Column(name = "last_sync_attempt")
    private LocalDateTime lastSyncAttempt;
    
    @Column(name = "next_retry_at")
    private LocalDateTime nextRetryAt;
    
    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    
    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    public enum SyncStatus {
        PENDING, SYNCING, SUCCESS, FAILED, RETRY
    }
    
    public enum SyncType {
        CREATE, UPDATE, DELETE
    }
}
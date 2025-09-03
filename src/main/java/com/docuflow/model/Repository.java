package com.docuflow.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Entity
@Table(name = "repositories", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"organization_id", "name"})
})
@EntityListeners(AuditingEntityListener.class)
@EqualsAndHashCode(callSuper = false)
public class Repository {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id", nullable = false)
    private Organization organization;
    
    @NotBlank(message = "Repository name is required")
    @Size(max = 255, message = "Repository name must be less than 255 characters")
    @Column(nullable = false)
    private String name;
    
    @NotBlank(message = "Repository URL is required")
    @Size(max = 500, message = "Repository URL must be less than 500 characters")
    @Column(nullable = false)
    private String url;
    
    @Column(name = "default_branch", length = 100)
    private String defaultBranch = "main";
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RepositoryStatus status = RepositoryStatus.ACTIVE;
    
    @Column(name = "last_scan_at")
    private LocalDateTime lastScanAt;
    
    @Column(name = "last_commit_hash", length = 40)
    private String lastCommitHash;
    
    @OneToMany(mappedBy = "repository", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<Branch> branches;
    
    @OneToMany(mappedBy = "repository", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<Diagram> diagrams;
    
    @OneToMany(mappedBy = "repository", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<WebhookConfig> webhookConfigs;
    
    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    
    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    public enum RepositoryStatus {
        ACTIVE, INACTIVE, SCANNING, ERROR
    }
}
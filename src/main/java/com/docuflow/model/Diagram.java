package com.docuflow.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "diagrams")
@EntityListeners(AuditingEntityListener.class)
@EqualsAndHashCode(callSuper = false)
public class Diagram {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "repository_id")
    private Repository repository;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "branch_id")
    private Branch branch;
    
    @NotNull(message = "Diagram type is required")
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DiagramType type;
    
    @Size(max = 500, message = "Title must be less than 500 characters")
    private String title;
    
    @Lob
    @Column(name = "mermaid_content", columnDefinition = "TEXT")
    private String mermaidContent;
    
    @Lob
    @Column(name = "svg_content", columnDefinition = "TEXT")
    private String svgContent;
    
    @Column(columnDefinition = "jsonb")
    private String metadata;
    
    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    
    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    public enum DiagramType {
        ARCHITECTURE, CLASS, ER, SEQUENCE, COMPONENT
    }
}
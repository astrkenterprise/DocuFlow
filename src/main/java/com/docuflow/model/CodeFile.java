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

@Data
@Entity
@Table(name = "code_files", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"branch_id", "file_path"})
})
@EntityListeners(AuditingEntityListener.class)
@EqualsAndHashCode(callSuper = false)
public class CodeFile {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;
    
    @NotBlank(message = "File path is required")
    @Size(max = 1000, message = "File path must be less than 1000 characters")
    @Column(name = "file_path", nullable = false)
    private String filePath;
    
    @NotBlank(message = "File name is required")
    @Size(max = 255, message = "File name must be less than 255 characters")
    @Column(name = "file_name", nullable = false)
    private String fileName;
    
    @NotBlank(message = "Language is required")
    @Size(max = 50, message = "Language must be less than 50 characters")
    @Column(nullable = false)
    private String language;
    
    @Lob
    @Column(columnDefinition = "TEXT")
    private String content;
    
    @Column(name = "file_hash", length = 64)
    private String fileHash;
    
    @Column(name = "lines_of_code")
    private Integer linesOfCode = 0;
    
    @OneToOne(mappedBy = "codeFile", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private Documentation documentation;
    
    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
    
    @LastModifiedDate
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
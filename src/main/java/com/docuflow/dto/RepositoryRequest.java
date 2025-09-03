package com.docuflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class RepositoryRequest {
    
    @NotBlank(message = "Repository name is required")
    private String name;
    
    @NotBlank(message = "Repository URL is required")
    private String url;
    
    @NotNull(message = "Organization ID is required")
    private Long organizationId;
    
    private String defaultBranch = "main";
}
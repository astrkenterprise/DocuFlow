package com.docuflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ChatRequest {
    
    @NotBlank(message = "Message is required")
    private String message;
    
    @NotNull(message = "Organization ID is required")
    private Long organizationId;
    
    @NotBlank(message = "Session ID is required")
    private String sessionId;
    
    private String userIdentifier;
}
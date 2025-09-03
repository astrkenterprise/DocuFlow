package com.docuflow.controller;

import com.docuflow.model.WebhookConfig;
import com.docuflow.service.WebhookService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/webhooks")
@RequiredArgsConstructor
@Slf4j
public class WebhookController {
    
    private final WebhookService webhookService;
    
    @PostMapping("/github/{repositoryId}")
    public ResponseEntity<Map<String, String>> handleGitHubWebhook(
            @PathVariable Long repositoryId,
            @RequestBody String payload,
            @RequestHeader(value = "X-Hub-Signature-256", required = false) String signature) {
        
        try {
            CompletableFuture<Void> processingFuture = webhookService.processGitHubWebhook(payload, signature, repositoryId);
            
            Map<String, String> response = Map.of(
                    "message", "Webhook received and processing initiated",
                    "repositoryId", repositoryId.toString(),
                    "status", "processing"
            );
            
            log.info("Received GitHub webhook for repository: {}", repositoryId);
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Error processing GitHub webhook: {}", e.getMessage(), e);
            
            Map<String, String> errorResponse = Map.of(
                    "error", "Failed to process webhook",
                    "message", e.getMessage()
            );
            
            return ResponseEntity.badRequest().body(errorResponse);
        }
    }
    
    @PostMapping("/config/{repositoryId}")
    public ResponseEntity<WebhookConfig> createWebhookConfig(
            @PathVariable Long repositoryId,
            @RequestParam String webhookUrl,
            @RequestParam(required = false) String secretToken) {
        
        try {
            WebhookConfig webhookConfig = webhookService.createWebhookConfig(repositoryId, webhookUrl, secretToken);
            
            log.info("Created webhook configuration for repository: {}", repositoryId);
            
            return ResponseEntity.ok(webhookConfig);
            
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
            
        } catch (Exception e) {
            log.error("Error creating webhook config: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }
    
    @GetMapping("/config/{repositoryId}")
    public ResponseEntity<WebhookConfig> getWebhookConfig(@PathVariable Long repositoryId) {
        WebhookConfig webhookConfig = webhookService.getWebhookConfig(repositoryId);
        
        if (webhookConfig != null) {
            return ResponseEntity.ok(webhookConfig);
        } else {
            return ResponseEntity.notFound().build();
        }
    }
    
    @PutMapping("/config/{repositoryId}/status")
    public ResponseEntity<Map<String, Object>> updateWebhookStatus(
            @PathVariable Long repositoryId,
            @RequestParam boolean isActive) {
        
        try {
            webhookService.updateWebhookStatus(repositoryId, isActive);
            
            Map<String, Object> response = Map.of(
                    "message", "Webhook status updated",
                    "repositoryId", repositoryId,
                    "isActive", isActive
            );
            
            return ResponseEntity.ok(response);
            
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
            
        } catch (Exception e) {
            log.error("Error updating webhook status: {}", e.getMessage(), e);
            return ResponseEntity.internalServerError().build();
        }
    }
    
    @GetMapping("/test")
    public ResponseEntity<Map<String, String>> testWebhookEndpoint() {
        Map<String, String> response = Map.of(
                "message", "Webhook endpoint is working",
                "timestamp", java.time.LocalDateTime.now().toString(),
                "status", "ok"
        );
        
        return ResponseEntity.ok(response);
    }
}
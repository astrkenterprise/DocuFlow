package com.docuflow.service;

import com.docuflow.model.Repository;
import com.docuflow.model.WebhookConfig;
import com.docuflow.repository.RepositoryRepository;
import com.docuflow.repository.WebhookConfigRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
@Slf4j
public class WebhookService {
    
    private final RepositoryRepository repositoryRepository;
    private final WebhookConfigRepository webhookConfigRepository;
    private final RepositoryScanner repositoryScanner;
    private final DocumentationService documentationService;
    private final DiagramService diagramService;
    private final ObjectMapper objectMapper;
    
    @Async
    @Transactional
    public CompletableFuture<Void> processGitHubWebhook(String payload, String signature, Long repositoryId) {
        try {
            Repository repository = repositoryRepository.findById(repositoryId)
                    .orElseThrow(() -> new IllegalArgumentException("Repository not found: " + repositoryId));
            
            WebhookConfig webhookConfig = webhookConfigRepository.findByRepositoryId(repositoryId)
                    .orElseThrow(() -> new IllegalArgumentException("Webhook config not found for repository: " + repositoryId));
            
            // Verify webhook signature
            if (!verifySignature(payload, signature, webhookConfig.getSecretToken())) {
                log.warn("Invalid webhook signature for repository: {}", repositoryId);
                return CompletableFuture.completedFuture(null);
            }
            
            // Parse webhook payload
            JsonNode webhookData = objectMapper.readTree(payload);
            String eventType = determineEventType(webhookData);
            
            log.info("Processing {} webhook for repository: {}", eventType, repository.getName());
            
            // Handle different webhook events
            switch (eventType) {
                case "push":
                    handlePushEvent(repository, webhookData);
                    break;
                case "pull_request":
                    handlePullRequestEvent(repository, webhookData);
                    break;
                case "release":
                    handleReleaseEvent(repository, webhookData);
                    break;
                default:
                    log.debug("Unhandled webhook event type: {}", eventType);
            }
            
        } catch (Exception e) {
            log.error("Error processing webhook for repository {}: {}", repositoryId, e.getMessage(), e);
        }
        
        return CompletableFuture.completedFuture(null);
    }
    
    private boolean verifySignature(String payload, String signature, String secretToken) {
        if (signature == null || secretToken == null) {
            return false;
        }
        
        try {
            String expectedSignature = "sha256=" + calculateHmacSha256(payload, secretToken);
            return signature.equals(expectedSignature);
            
        } catch (Exception e) {
            log.error("Error verifying webhook signature: {}", e.getMessage());
            return false;
        }
    }
    
    private String calculateHmacSha256(String data, String key) throws NoSuchAlgorithmException, InvalidKeyException {
        Mac mac = Mac.getInstance("HmacSHA256");
        SecretKeySpec secretKeySpec = new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        mac.init(secretKeySpec);
        
        byte[] hash = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        StringBuilder result = new StringBuilder();
        
        for (byte b : hash) {
            result.append(String.format("%02x", b));
        }
        
        return result.toString();
    }
    
    private String determineEventType(JsonNode webhookData) {
        // GitHub webhook event detection
        if (webhookData.has("commits")) {
            return "push";
        } else if (webhookData.has("pull_request")) {
            return "pull_request";
        } else if (webhookData.has("release")) {
            return "release";
        }
        
        return "unknown";
    }
    
    private void handlePushEvent(Repository repository, JsonNode webhookData) {
        try {
            String branchRef = webhookData.path("ref").asText();
            String branchName = branchRef.replace("refs/heads/", "");
            
            JsonNode commits = webhookData.path("commits");
            int commitCount = commits.size();
            
            log.info("Push event: {} commits to branch {} in repository {}", 
                    commitCount, branchName, repository.getName());
            
            // Trigger repository scan
            repositoryScanner.scanRepository(repository.getId());
            
            log.info("Triggered repository scan for push event");
            
        } catch (Exception e) {
            log.error("Error handling push event: {}", e.getMessage(), e);
        }
    }
    
    private void handlePullRequestEvent(Repository repository, JsonNode webhookData) {
        try {
            String action = webhookData.path("action").asText();
            String prNumber = webhookData.path("pull_request").path("number").asText();
            String sourceBranch = webhookData.path("pull_request").path("head").path("ref").asText();
            String targetBranch = webhookData.path("pull_request").path("base").path("ref").asText();
            
            log.info("Pull request {} event: PR #{} from {} to {} in repository {}", 
                    action, prNumber, sourceBranch, targetBranch, repository.getName());
            
            // For opened or synchronized PRs, scan the source branch
            if ("opened".equals(action) || "synchronize".equals(action)) {
                repositoryScanner.scanRepository(repository.getId());
                log.info("Triggered repository scan for pull request event");
            }
            
        } catch (Exception e) {
            log.error("Error handling pull request event: {}", e.getMessage(), e);
        }
    }
    
    private void handleReleaseEvent(Repository repository, JsonNode webhookData) {
        try {
            String action = webhookData.path("action").asText();
            String tagName = webhookData.path("release").path("tag_name").asText();
            
            log.info("Release {} event: tag {} in repository {}", action, tagName, repository.getName());
            
            // For published releases, do a full scan and regenerate diagrams
            if ("published".equals(action)) {
                repositoryScanner.scanRepository(repository.getId()).thenRun(() -> {
                    // Regenerate architecture diagrams for the release
                    diagramService.generateArchitectureDiagram(repository);
                    diagramService.generateERDiagram(repository);
                });
                
                log.info("Triggered full repository scan and diagram generation for release event");
            }
            
        } catch (Exception e) {
            log.error("Error handling release event: {}", e.getMessage(), e);
        }
    }
    
    @Transactional
    public WebhookConfig createWebhookConfig(Long repositoryId, String webhookUrl, String secretToken) {
        Repository repository = repositoryRepository.findById(repositoryId)
                .orElseThrow(() -> new IllegalArgumentException("Repository not found: " + repositoryId));
        
        // Remove existing webhook config if exists
        webhookConfigRepository.findByRepositoryId(repositoryId)
                .ifPresent(webhookConfigRepository::delete);
        
        WebhookConfig webhookConfig = new WebhookConfig();
        webhookConfig.setRepository(repository);
        webhookConfig.setWebhookUrl(webhookUrl);
        webhookConfig.setSecretToken(secretToken);
        webhookConfig.setIsActive(true);
        
        return webhookConfigRepository.save(webhookConfig);
    }
    
    @Transactional
    public void updateWebhookStatus(Long repositoryId, boolean isActive) {
        WebhookConfig webhookConfig = webhookConfigRepository.findByRepositoryId(repositoryId)
                .orElseThrow(() -> new IllegalArgumentException("Webhook config not found for repository: " + repositoryId));
        
        webhookConfig.setIsActive(isActive);
        webhookConfigRepository.save(webhookConfig);
        
        log.info("Updated webhook status for repository {}: {}", repositoryId, isActive ? "active" : "inactive");
    }
    
    @Transactional(readOnly = true)
    public WebhookConfig getWebhookConfig(Long repositoryId) {
        return webhookConfigRepository.findByRepositoryId(repositoryId)
                .orElse(null);
    }
}
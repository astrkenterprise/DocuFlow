package com.docuflow.connector.impl;

import com.docuflow.connector.DocumentationConnector;
import com.docuflow.model.Documentation;
import com.docuflow.model.Diagram;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class ConfluenceConnector implements DocumentationConnector {
    
    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper;
    
    @Override
    public ConnectorType getType() {
        return ConnectorType.CONFLUENCE;
    }
    
    @Override
    public String getDisplayName() {
        return "Atlassian Confluence";
    }
    
    @Override
    public boolean testConnection(Map<String, String> config) {
        try {
            String baseUrl = config.get("baseUrl");
            String username = config.get("username");
            String apiToken = config.get("apiToken");
            
            HttpHeaders headers = createHeaders(username, apiToken);
            HttpEntity<String> entity = new HttpEntity<>(headers);
            
            ResponseEntity<String> response = restTemplate.exchange(
                    baseUrl + "/rest/api/user/current",
                    HttpMethod.GET,
                    entity,
                    String.class
            );
            
            return response.getStatusCode() == HttpStatus.OK;
            
        } catch (Exception e) {
            log.error("Failed to test Confluence connection: {}", e.getMessage());
            return false;
        }
    }
    
    @Override
    public String publishDocumentation(Documentation documentation, Map<String, String> config) {
        try {
            String baseUrl = config.get("baseUrl");
            String username = config.get("username");
            String apiToken = config.get("apiToken");
            String spaceKey = config.get("spaceKey");
            String parentPageId = config.get("parentPageId");
            
            // Create page content
            Map<String, Object> pageData = new HashMap<>();
            pageData.put("type", "page");
            pageData.put("title", documentation.getTitle());
            
            // Set space
            Map<String, Object> space = new HashMap<>();
            space.put("key", spaceKey);
            pageData.put("space", space);
            
            // Set parent page if specified
            if (parentPageId != null && !parentPageId.trim().isEmpty()) {
                Map<String, Object> ancestor = new HashMap<>();
                ancestor.put("id", parentPageId);
                pageData.put("ancestors", new Object[]{ancestor});
            }
            
            // Convert markdown to Confluence storage format
            String confluenceContent = convertMarkdownToConfluenceFormat(documentation.getContent());
            
            Map<String, Object> body = new HashMap<>();
            Map<String, Object> storage = new HashMap<>();
            storage.put("value", confluenceContent);
            storage.put("representation", "storage");
            body.put("storage", storage);
            pageData.put("body", body);
            
            HttpHeaders headers = createHeaders(username, apiToken);
            headers.setContentType(MediaType.APPLICATION_JSON);
            
            String jsonPayload = objectMapper.writeValueAsString(pageData);
            HttpEntity<String> entity = new HttpEntity<>(jsonPayload, headers);
            
            ResponseEntity<String> response = restTemplate.exchange(
                    baseUrl + "/rest/api/content",
                    HttpMethod.POST,
                    entity,
                    String.class
            );
            
            if (response.getStatusCode() == HttpStatus.OK) {
                JsonNode responseNode = objectMapper.readTree(response.getBody());
                String pageId = responseNode.get("id").asText();
                String pageUrl = baseUrl + "/pages/viewpage.action?pageId=" + pageId;
                
                log.info("Successfully published documentation to Confluence: {}", pageUrl);
                return pageId;
            } else {
                throw new RuntimeException("Failed to publish to Confluence: " + response.getStatusCode());
            }
            
        } catch (Exception e) {
            log.error("Error publishing documentation to Confluence: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to publish to Confluence", e);
        }
    }
    
    @Override
    public String updateDocumentation(Documentation documentation, String externalId, Map<String, String> config) {
        try {
            String baseUrl = config.get("baseUrl");
            String username = config.get("username");
            String apiToken = config.get("apiToken");
            
            // First, get the current page to retrieve version number
            HttpHeaders headers = createHeaders(username, apiToken);
            HttpEntity<String> getEntity = new HttpEntity<>(headers);
            
            ResponseEntity<String> currentPageResponse = restTemplate.exchange(
                    baseUrl + "/rest/api/content/" + externalId,
                    HttpMethod.GET,
                    getEntity,
                    String.class
            );
            
            JsonNode currentPage = objectMapper.readTree(currentPageResponse.getBody());
            int currentVersion = currentPage.get("version").get("number").asInt();
            
            // Update page content
            Map<String, Object> pageData = new HashMap<>();
            pageData.put("type", "page");
            pageData.put("title", documentation.getTitle());
            
            // Increment version
            Map<String, Object> version = new HashMap<>();
            version.put("number", currentVersion + 1);
            pageData.put("version", version);
            
            // Convert markdown to Confluence storage format
            String confluenceContent = convertMarkdownToConfluenceFormat(documentation.getContent());
            
            Map<String, Object> body = new HashMap<>();
            Map<String, Object> storage = new HashMap<>();
            storage.put("value", confluenceContent);
            storage.put("representation", "storage");
            body.put("storage", storage);
            pageData.put("body", body);
            
            headers.setContentType(MediaType.APPLICATION_JSON);
            String jsonPayload = objectMapper.writeValueAsString(pageData);
            HttpEntity<String> entity = new HttpEntity<>(jsonPayload, headers);
            
            ResponseEntity<String> response = restTemplate.exchange(
                    baseUrl + "/rest/api/content/" + externalId,
                    HttpMethod.PUT,
                    entity,
                    String.class
            );
            
            if (response.getStatusCode() == HttpStatus.OK) {
                log.info("Successfully updated documentation in Confluence: {}", externalId);
                return externalId;
            } else {
                throw new RuntimeException("Failed to update Confluence page: " + response.getStatusCode());
            }
            
        } catch (Exception e) {
            log.error("Error updating documentation in Confluence: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to update Confluence page", e);
        }
    }
    
    @Override
    public String publishDiagram(Diagram diagram, Map<String, String> config) {
        try {
            String baseUrl = config.get("baseUrl");
            String username = config.get("username");
            String apiToken = config.get("apiToken");
            String spaceKey = config.get("spaceKey");
            String parentPageId = config.get("parentPageId");
            
            // Create page with Mermaid diagram
            Map<String, Object> pageData = new HashMap<>();
            pageData.put("type", "page");
            pageData.put("title", diagram.getTitle());
            
            Map<String, Object> space = new HashMap<>();
            space.put("key", spaceKey);
            pageData.put("space", space);
            
            if (parentPageId != null && !parentPageId.trim().isEmpty()) {
                Map<String, Object> ancestor = new HashMap<>();
                ancestor.put("id", parentPageId);
                pageData.put("ancestors", new Object[]{ancestor});
            }
            
            // Create Confluence content with Mermaid diagram
            String confluenceContent = createDiagramContent(diagram);
            
            Map<String, Object> body = new HashMap<>();
            Map<String, Object> storage = new HashMap<>();
            storage.put("value", confluenceContent);
            storage.put("representation", "storage");
            body.put("storage", storage);
            pageData.put("body", body);
            
            HttpHeaders headers = createHeaders(username, apiToken);
            headers.setContentType(MediaType.APPLICATION_JSON);
            
            String jsonPayload = objectMapper.writeValueAsString(pageData);
            HttpEntity<String> entity = new HttpEntity<>(jsonPayload, headers);
            
            ResponseEntity<String> response = restTemplate.exchange(
                    baseUrl + "/rest/api/content",
                    HttpMethod.POST,
                    entity,
                    String.class
            );
            
            if (response.getStatusCode() == HttpStatus.OK) {
                JsonNode responseNode = objectMapper.readTree(response.getBody());
                String pageId = responseNode.get("id").asText();
                
                log.info("Successfully published diagram to Confluence: {}", pageId);
                return pageId;
            } else {
                throw new RuntimeException("Failed to publish diagram to Confluence: " + response.getStatusCode());
            }
            
        } catch (Exception e) {
            log.error("Error publishing diagram to Confluence: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to publish diagram to Confluence", e);
        }
    }
    
    @Override
    public void deleteDocumentation(String externalId, Map<String, String> config) {
        try {
            String baseUrl = config.get("baseUrl");
            String username = config.get("username");
            String apiToken = config.get("apiToken");
            
            HttpHeaders headers = createHeaders(username, apiToken);
            HttpEntity<String> entity = new HttpEntity<>(headers);
            
            restTemplate.exchange(
                    baseUrl + "/rest/api/content/" + externalId,
                    HttpMethod.DELETE,
                    entity,
                    String.class
            );
            
            log.info("Successfully deleted documentation from Confluence: {}", externalId);
            
        } catch (Exception e) {
            log.error("Error deleting documentation from Confluence: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to delete from Confluence", e);
        }
    }
    
    @Override
    public Map<String, String> getRequiredConfig() {
        Map<String, String> config = new HashMap<>();
        config.put("baseUrl", "Confluence instance URL (e.g., https://company.atlassian.net/wiki)");
        config.put("username", "Confluence username or email");
        config.put("apiToken", "Confluence API token");
        config.put("spaceKey", "Space key where documents will be published");
        config.put("parentPageId", "Parent page ID (optional)");
        return config;
    }
    
    @Override
    public boolean supportsContentType(ContentType contentType) {
        return true; // Confluence supports all content types
    }
    
    private HttpHeaders createHeaders(String username, String apiToken) {
        HttpHeaders headers = new HttpHeaders();
        String auth = username + ":" + apiToken;
        String encodedAuth = Base64.getEncoder().encodeToString(auth.getBytes());
        headers.set("Authorization", "Basic " + encodedAuth);
        return headers;
    }
    
    private String convertMarkdownToConfluenceFormat(String markdown) {
        if (markdown == null) return "";
        
        // Basic markdown to Confluence storage format conversion
        String confluenceContent = markdown
                // Headers
                .replaceAll("# (.*)", "<h1>$1</h1>")
                .replaceAll("## (.*)", "<h2>$1</h2>")
                .replaceAll("### (.*)", "<h3>$1</h3>")
                .replaceAll("#### (.*)", "<h4>$1</h4>")
                
                // Bold and italic
                .replaceAll("\\*\\*(.*?)\\*\\*", "<strong>$1</strong>")
                .replaceAll("\\*(.*?)\\*", "<em>$1</em>")
                
                // Code blocks
                .replaceAll("```([\\s\\S]*?)```", "<ac:structured-macro ac:name=\"code\"><ac:plain-text-body><![CDATA[$1]]></ac:plain-text-body></ac:structured-macro>")
                .replaceAll("`([^`]+)`", "<code>$1</code>")
                
                // Lists
                .replaceAll("^- (.*)", "<li>$1</li>")
                .replaceAll("^\\d+\\. (.*)", "<li>$1</li>")
                
                // Line breaks
                .replaceAll("\n", "<br/>");
        
        return "<div>" + confluenceContent + "</div>";
    }
    
    private String createDiagramContent(Diagram diagram) {
        StringBuilder content = new StringBuilder();
        content.append("<h2>").append(diagram.getTitle()).append("</h2>");
        content.append("<p>This diagram was automatically generated by DocuFlow.</p>");
        
        // Add Mermaid diagram using Confluence macro
        content.append("<ac:structured-macro ac:name=\"code\">");
        content.append("<ac:parameter ac:name=\"language\">mermaid</ac:parameter>");
        content.append("<ac:plain-text-body><![CDATA[");
        content.append(diagram.getMermaidContent());
        content.append("]]></ac:plain-text-body>");
        content.append("</ac:structured-macro>");
        
        content.append("<p><em>Diagram Type: ").append(diagram.getType()).append("</em></p>");
        content.append("<p><em>Generated: ").append(diagram.getCreatedAt()).append("</em></p>");
        
        return content.toString();
    }
}
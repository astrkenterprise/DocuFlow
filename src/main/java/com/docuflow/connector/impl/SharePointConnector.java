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

import java.util.HashMap;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class SharePointConnector implements DocumentationConnector {
    
    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper;
    
    @Override
    public ConnectorType getType() {
        return ConnectorType.SHAREPOINT;
    }
    
    @Override
    public String getDisplayName() {
        return "Microsoft SharePoint";
    }
    
    @Override
    public boolean testConnection(Map<String, String> config) {
        try {
            String accessToken = getAccessToken(config);
            String siteUrl = config.get("siteUrl");
            
            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(accessToken);
            HttpEntity<String> entity = new HttpEntity<>(headers);
            
            ResponseEntity<String> response = restTemplate.exchange(
                    siteUrl + "/_api/web",
                    HttpMethod.GET,
                    entity,
                    String.class
            );
            
            return response.getStatusCode() == HttpStatus.OK;
            
        } catch (Exception e) {
            log.error("Failed to test SharePoint connection: {}", e.getMessage());
            return false;
        }
    }
    
    @Override
    public String publishDocumentation(Documentation documentation, Map<String, String> config) {
        try {
            String accessToken = getAccessToken(config);
            String siteUrl = config.get("siteUrl");
            String libraryName = config.get("libraryName");
            
            // Create HTML content with SharePoint styling
            String htmlContent = convertToSharePointHTML(documentation);
            
            // Upload as HTML file to SharePoint document library
            String fileName = sanitizeFileName(documentation.getTitle()) + ".html";
            String uploadUrl = siteUrl + "/_api/web/lists/getbytitle('" + libraryName + "')/RootFolder/Files/add(url='" + fileName + "',overwrite=true)";
            
            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(accessToken);
            headers.setContentType(MediaType.TEXT_HTML);
            
            HttpEntity<String> entity = new HttpEntity<>(htmlContent, headers);
            
            ResponseEntity<String> response = restTemplate.exchange(
                    uploadUrl,
                    HttpMethod.POST,
                    entity,
                    String.class
            );
            
            if (response.getStatusCode() == HttpStatus.OK) {
                JsonNode responseNode = objectMapper.readTree(response.getBody());
                String fileUrl = responseNode.path("d").path("ServerRelativeUrl").asText();
                
                // Set metadata for the file
                setFileMetadata(siteUrl, libraryName, fileName, documentation, accessToken);
                
                log.info("Successfully published documentation to SharePoint: {}", fileUrl);
                return fileUrl;
            } else {
                throw new RuntimeException("Failed to publish to SharePoint: " + response.getStatusCode());
            }
            
        } catch (Exception e) {
            log.error("Error publishing documentation to SharePoint: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to publish to SharePoint", e);
        }
    }
    
    @Override
    public String updateDocumentation(Documentation documentation, String externalId, Map<String, String> config) {
        try {
            String accessToken = getAccessToken(config);
            String siteUrl = config.get("siteUrl");
            
            // Update file content
            String htmlContent = convertToSharePointHTML(documentation);
            
            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(accessToken);
            headers.setContentType(MediaType.TEXT_HTML);
            
            HttpEntity<String> entity = new HttpEntity<>(htmlContent, headers);
            
            // Use the external ID as the file path for updating
            String updateUrl = siteUrl + "/_api/web/getfilebyserverrelativeurl('" + externalId + "')/$value";
            
            ResponseEntity<String> response = restTemplate.exchange(
                    updateUrl,
                    HttpMethod.POST,
                    entity,
                    String.class
            );
            
            if (response.getStatusCode() == HttpStatus.OK || response.getStatusCode() == HttpStatus.NO_CONTENT) {
                log.info("Successfully updated documentation in SharePoint: {}", externalId);
                return externalId;
            } else {
                throw new RuntimeException("Failed to update SharePoint file: " + response.getStatusCode());
            }
            
        } catch (Exception e) {
            log.error("Error updating documentation in SharePoint: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to update SharePoint file", e);
        }
    }
    
    @Override
    public String publishDiagram(Diagram diagram, Map<String, String> config) {
        try {
            String accessToken = getAccessToken(config);
            String siteUrl = config.get("siteUrl");
            String libraryName = config.get("libraryName");
            
            // Create HTML content with embedded Mermaid diagram
            String htmlContent = convertDiagramToSharePointHTML(diagram);
            
            String fileName = sanitizeFileName(diagram.getTitle()) + "_diagram.html";
            String uploadUrl = siteUrl + "/_api/web/lists/getbytitle('" + libraryName + "')/RootFolder/Files/add(url='" + fileName + "',overwrite=true)";
            
            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(accessToken);
            headers.setContentType(MediaType.TEXT_HTML);
            
            HttpEntity<String> entity = new HttpEntity<>(htmlContent, headers);
            
            ResponseEntity<String> response = restTemplate.exchange(
                    uploadUrl,
                    HttpMethod.POST,
                    entity,
                    String.class
            );
            
            if (response.getStatusCode() == HttpStatus.OK) {
                JsonNode responseNode = objectMapper.readTree(response.getBody());
                String fileUrl = responseNode.path("d").path("ServerRelativeUrl").asText();
                
                log.info("Successfully published diagram to SharePoint: {}", fileUrl);
                return fileUrl;
            } else {
                throw new RuntimeException("Failed to publish diagram to SharePoint: " + response.getStatusCode());
            }
            
        } catch (Exception e) {
            log.error("Error publishing diagram to SharePoint: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to publish diagram to SharePoint", e);
        }
    }
    
    @Override
    public void deleteDocumentation(String externalId, Map<String, String> config) {
        try {
            String accessToken = getAccessToken(config);
            String siteUrl = config.get("siteUrl");
            
            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(accessToken);
            HttpEntity<String> entity = new HttpEntity<>(headers);
            
            String deleteUrl = siteUrl + "/_api/web/getfilebyserverrelativeurl('" + externalId + "')";
            
            restTemplate.exchange(
                    deleteUrl,
                    HttpMethod.DELETE,
                    entity,
                    String.class
            );
            
            log.info("Successfully deleted documentation from SharePoint: {}", externalId);
            
        } catch (Exception e) {
            log.error("Error deleting documentation from SharePoint: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to delete from SharePoint", e);
        }
    }
    
    @Override
    public Map<String, String> getRequiredConfig() {
        Map<String, String> config = new HashMap<>();
        config.put("tenantId", "Azure AD Tenant ID");
        config.put("clientId", "Azure AD Application (Client) ID");
        config.put("clientSecret", "Azure AD Application Client Secret");
        config.put("siteUrl", "SharePoint site URL (e.g., https://company.sharepoint.com/sites/docs)");
        config.put("libraryName", "Document library name where files will be uploaded");
        return config;
    }
    
    @Override
    public boolean supportsContentType(ContentType contentType) {
        return true; // SharePoint supports all content types
    }
    
    private String getAccessToken(Map<String, String> config) {
        try {
            String tenantId = config.get("tenantId");
            String clientId = config.get("clientId");
            String clientSecret = config.get("clientSecret");
            
            String tokenUrl = "https://login.microsoftonline.com/" + tenantId + "/oauth2/v2.0/token";
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
            
            String body = "grant_type=client_credentials" +
                    "&client_id=" + clientId +
                    "&client_secret=" + clientSecret +
                    "&scope=https://graph.microsoft.com/.default";
            
            HttpEntity<String> entity = new HttpEntity<>(body, headers);
            
            ResponseEntity<String> response = restTemplate.exchange(
                    tokenUrl,
                    HttpMethod.POST,
                    entity,
                    String.class
            );
            
            if (response.getStatusCode() == HttpStatus.OK) {
                JsonNode tokenResponse = objectMapper.readTree(response.getBody());
                return tokenResponse.get("access_token").asText();
            } else {
                throw new RuntimeException("Failed to get access token");
            }
            
        } catch (Exception e) {
            log.error("Error getting SharePoint access token: {}", e.getMessage());
            throw new RuntimeException("Failed to authenticate with SharePoint", e);
        }
    }
    
    private String convertToSharePointHTML(Documentation documentation) {
        StringBuilder html = new StringBuilder();
        
        // SharePoint-styled HTML template
        html.append("<!DOCTYPE html>");
        html.append("<html>");
        html.append("<head>");
        html.append("<meta charset='UTF-8'>");
        html.append("<title>").append(escapeHtml(documentation.getTitle())).append("</title>");
        html.append("<style>");
        html.append(getSharePointCSS());
        html.append("</style>");
        html.append("</head>");
        html.append("<body>");
        
        // Header section
        html.append("<div class='ms-documentHeader'>");
        html.append("<h1 class='ms-font-xxl'>").append(escapeHtml(documentation.getTitle())).append("</h1>");
        html.append("<div class='ms-documentInfo'>");
        html.append("<span class='ms-fontColor-themePrimary'>File: </span>");
        html.append("<span>").append(escapeHtml(documentation.getCodeFile().getFilePath())).append("</span><br>");
        html.append("<span class='ms-fontColor-themePrimary'>Language: </span>");
        html.append("<span>").append(escapeHtml(documentation.getCodeFile().getLanguage())).append("</span><br>");
        html.append("<span class='ms-fontColor-themePrimary'>Generated: </span>");
        html.append("<span>").append(documentation.getAiGeneratedAt()).append("</span>");
        html.append("</div>");
        html.append("</div>");
        
        // Summary section
        if (documentation.getSummary() != null && !documentation.getSummary().trim().isEmpty()) {
            html.append("<div class='ms-callout ms-callout--info'>");
            html.append("<div class='ms-callout-main'>");
            html.append("<div class='ms-callout-header'>");
            html.append("<p class='ms-callout-title'>Summary</p>");
            html.append("</div>");
            html.append("<div class='ms-callout-inner'>");
            html.append("<p>").append(escapeHtml(documentation.getSummary())).append("</p>");
            html.append("</div>");
            html.append("</div>");
            html.append("</div>");
        }
        
        // Main content
        html.append("<div class='ms-documentContent'>");
        html.append(convertMarkdownToSharePointHTML(documentation.getContent()));
        html.append("</div>");
        
        // Footer
        html.append("<div class='ms-documentFooter'>");
        html.append("<hr class='ms-divider'>");
        html.append("<p class='ms-fontSize-s ms-fontColor-neutralSecondary'>");
        html.append("Generated by DocuFlow AI Documentation Tool");
        html.append("</p>");
        html.append("</div>");
        
        html.append("</body>");
        html.append("</html>");
        
        return html.toString();
    }
    
    private String convertDiagramToSharePointHTML(Diagram diagram) {
        StringBuilder html = new StringBuilder();
        
        html.append("<!DOCTYPE html>");
        html.append("<html>");
        html.append("<head>");
        html.append("<meta charset='UTF-8'>");
        html.append("<title>").append(escapeHtml(diagram.getTitle())).append("</title>");
        html.append("<style>");
        html.append(getSharePointCSS());
        html.append("</style>");
        html.append("<script src='https://cdn.jsdelivr.net/npm/mermaid/dist/mermaid.min.js'></script>");
        html.append("</head>");
        html.append("<body>");
        
        html.append("<div class='ms-documentHeader'>");
        html.append("<h1 class='ms-font-xxl'>").append(escapeHtml(diagram.getTitle())).append("</h1>");
        html.append("<div class='ms-documentInfo'>");
        html.append("<span class='ms-fontColor-themePrimary'>Type: </span>");
        html.append("<span>").append(diagram.getType()).append("</span><br>");
        html.append("<span class='ms-fontColor-themePrimary'>Generated: </span>");
        html.append("<span>").append(diagram.getCreatedAt()).append("</span>");
        html.append("</div>");
        html.append("</div>");
        
        // Mermaid diagram
        html.append("<div class='ms-documentContent'>");
        html.append("<div class='mermaid'>");
        html.append(diagram.getMermaidContent());
        html.append("</div>");
        html.append("</div>");
        
        // Initialize Mermaid
        html.append("<script>");
        html.append("mermaid.initialize({startOnLoad:true});");
        html.append("</script>");
        
        html.append("</body>");
        html.append("</html>");
        
        return html.toString();
    }
    
    private String getSharePointCSS() {
        return """
            body {
                font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif;
                line-height: 1.6;
                color: #323130;
                max-width: 1200px;
                margin: 0 auto;
                padding: 20px;
                background-color: #faf9f8;
            }
            
            .ms-documentHeader {
                background-color: #ffffff;
                padding: 24px;
                border-radius: 4px;
                box-shadow: 0 1px 3px rgba(0,0,0,0.1);
                margin-bottom: 24px;
            }
            
            .ms-font-xxl {
                font-size: 32px;
                font-weight: 600;
                color: #0078d4;
                margin: 0 0 16px 0;
            }
            
            .ms-documentInfo {
                font-size: 14px;
                line-height: 1.4;
            }
            
            .ms-fontColor-themePrimary {
                color: #0078d4;
                font-weight: 600;
            }
            
            .ms-documentContent {
                background-color: #ffffff;
                padding: 24px;
                border-radius: 4px;
                box-shadow: 0 1px 3px rgba(0,0,0,0.1);
                margin-bottom: 24px;
            }
            
            .ms-callout {
                padding: 16px;
                margin: 16px 0;
                border-radius: 4px;
                border-left: 4px solid;
            }
            
            .ms-callout--info {
                background-color: #deecf9;
                border-left-color: #0078d4;
            }
            
            .ms-callout-title {
                font-weight: 600;
                margin: 0 0 8px 0;
                color: #0078d4;
            }
            
            .ms-documentFooter {
                text-align: center;
                margin-top: 24px;
            }
            
            .ms-divider {
                border: none;
                height: 1px;
                background-color: #d2d0ce;
                margin: 16px 0;
            }
            
            .ms-fontSize-s {
                font-size: 12px;
            }
            
            .ms-fontColor-neutralSecondary {
                color: #605e5c;
            }
            
            h1, h2, h3, h4, h5, h6 {
                color: #323130;
                margin-top: 24px;
                margin-bottom: 12px;
            }
            
            pre {
                background-color: #f8f8f8;
                border: 1px solid #d2d0ce;
                border-radius: 4px;
                padding: 16px;
                overflow-x: auto;
            }
            
            code {
                background-color: #f8f8f8;
                padding: 2px 4px;
                border-radius: 2px;
                font-family: 'Courier New', monospace;
            }
            
            .mermaid {
                text-align: center;
                margin: 24px 0;
            }
            """;
    }
    
    private String convertMarkdownToSharePointHTML(String markdown) {
        if (markdown == null) return "";
        
        // Basic markdown to HTML conversion with SharePoint styling
        String html = markdown
                // Headers
                .replaceAll("# (.*)", "<h1>$1</h1>")
                .replaceAll("## (.*)", "<h2>$1</h2>")
                .replaceAll("### (.*)", "<h3>$1</h3>")
                .replaceAll("#### (.*)", "<h4>$1</h4>")
                
                // Bold and italic
                .replaceAll("\\*\\*(.*?)\\*\\*", "<strong>$1</strong>")
                .replaceAll("\\*(.*?)\\*", "<em>$1</em>")
                
                // Code blocks
                .replaceAll("```([\\s\\S]*?)```", "<pre><code>$1</code></pre>")
                .replaceAll("`([^`]+)`", "<code>$1</code>")
                
                // Lists
                .replaceAll("^- (.*)", "<li>$1</li>")
                .replaceAll("^\\d+\\. (.*)", "<li>$1</li>")
                
                // Paragraphs
                .replaceAll("\n\n", "</p><p>")
                .replaceAll("\n", "<br>");
        
        return "<p>" + html + "</p>";
    }
    
    private String sanitizeFileName(String fileName) {
        if (fileName == null) return "document";
        return fileName.replaceAll("[^a-zA-Z0-9._-]", "_");
    }
    
    private String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                  .replace("<", "&lt;")
                  .replace(">", "&gt;")
                  .replace("\"", "&quot;")
                  .replace("'", "&#x27;");
    }
    
    private void setFileMetadata(String siteUrl, String libraryName, String fileName, 
                                Documentation documentation, String accessToken) {
        try {
            // Set custom metadata on the file
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("Title", documentation.getTitle());
            metadata.put("DocuFlowLanguage", documentation.getCodeFile().getLanguage());
            metadata.put("DocuFlowFilePath", documentation.getCodeFile().getFilePath());
            
            String metadataUrl = siteUrl + "/_api/web/lists/getbytitle('" + libraryName + "')/items" +
                    "?$filter=FileLeafRef eq '" + fileName + "'";
            
            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(accessToken);
            headers.setContentType(MediaType.APPLICATION_JSON);
            
            String jsonPayload = objectMapper.writeValueAsString(metadata);
            HttpEntity<String> entity = new HttpEntity<>(jsonPayload, headers);
            
            // This is a simplified approach - full implementation would handle the SharePoint list item update properly
            log.debug("Setting metadata for file: {}", fileName);
            
        } catch (Exception e) {
            log.warn("Could not set file metadata: {}", e.getMessage());
        }
    }
}
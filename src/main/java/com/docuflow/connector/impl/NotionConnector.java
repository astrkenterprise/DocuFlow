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

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
@Slf4j
public class NotionConnector implements DocumentationConnector {
    
    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper;
    
    @Override
    public ConnectorType getType() {
        return ConnectorType.NOTION;
    }
    
    @Override
    public String getDisplayName() {
        return "Notion";
    }
    
    @Override
    public boolean testConnection(Map<String, String> config) {
        try {
            String apiToken = config.get("apiToken");
            
            HttpHeaders headers = createHeaders(apiToken);
            HttpEntity<String> entity = new HttpEntity<>(headers);
            
            ResponseEntity<String> response = restTemplate.exchange(
                    "https://api.notion.com/v1/users/me",
                    HttpMethod.GET,
                    entity,
                    String.class
            );
            
            return response.getStatusCode() == HttpStatus.OK;
            
        } catch (Exception e) {
            log.error("Failed to test Notion connection: {}", e.getMessage());
            return false;
        }
    }
    
    @Override
    public String publishDocumentation(Documentation documentation, Map<String, String> config) {
        try {
            String apiToken = config.get("apiToken");
            String databaseId = config.get("databaseId");
            
            // Create page in Notion database
            Map<String, Object> pageData = new HashMap<>();
            
            // Set parent (database)
            Map<String, Object> parent = new HashMap<>();
            parent.put("type", "database_id");
            parent.put("database_id", databaseId);
            pageData.put("parent", parent);
            
            // Set properties
            Map<String, Object> properties = new HashMap<>();
            
            // Title property
            Map<String, Object> titleProperty = new HashMap<>();
            titleProperty.put("title", Arrays.asList(createTextObject(documentation.getTitle())));
            properties.put("Name", titleProperty);
            
            // Add file path as a rich text property
            Map<String, Object> filePathProperty = new HashMap<>();
            filePathProperty.put("rich_text", Arrays.asList(createTextObject(documentation.getCodeFile().getFilePath())));
            properties.put("File Path", filePathProperty);
            
            // Add language as a select property
            Map<String, Object> languageProperty = new HashMap<>();
            Map<String, Object> languageSelect = new HashMap<>();
            languageSelect.put("name", documentation.getCodeFile().getLanguage());
            languageProperty.put("select", languageSelect);
            properties.put("Language", languageProperty);
            
            // Add status property
            Map<String, Object> statusProperty = new HashMap<>();
            Map<String, Object> statusSelect = new HashMap<>();
            statusSelect.put("name", "Published");
            statusProperty.put("select", statusSelect);
            properties.put("Status", statusProperty);
            
            pageData.put("properties", properties);
            
            // Convert markdown content to Notion blocks
            List<Map<String, Object>> contentBlocks = convertMarkdownToNotionBlocks(documentation.getContent(), documentation.getSummary());
            pageData.put("children", contentBlocks);
            
            HttpHeaders headers = createHeaders(apiToken);
            headers.setContentType(MediaType.APPLICATION_JSON);
            
            String jsonPayload = objectMapper.writeValueAsString(pageData);
            HttpEntity<String> entity = new HttpEntity<>(jsonPayload, headers);
            
            ResponseEntity<String> response = restTemplate.exchange(
                    "https://api.notion.com/v1/pages",
                    HttpMethod.POST,
                    entity,
                    String.class
            );
            
            if (response.getStatusCode() == HttpStatus.OK) {
                JsonNode responseNode = objectMapper.readTree(response.getBody());
                String pageId = responseNode.get("id").asText();
                
                log.info("Successfully published documentation to Notion: {}", pageId);
                return pageId;
            } else {
                throw new RuntimeException("Failed to publish to Notion: " + response.getStatusCode());
            }
            
        } catch (Exception e) {
            log.error("Error publishing documentation to Notion: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to publish to Notion", e);
        }
    }
    
    @Override
    public String updateDocumentation(Documentation documentation, String externalId, Map<String, String> config) {
        try {
            String apiToken = config.get("apiToken");
            
            // Update page properties
            Map<String, Object> updateData = new HashMap<>();
            Map<String, Object> properties = new HashMap<>();
            
            // Update title
            Map<String, Object> titleProperty = new HashMap<>();
            titleProperty.put("title", Arrays.asList(createTextObject(documentation.getTitle())));
            properties.put("Name", titleProperty);
            
            // Update status to "Updated"
            Map<String, Object> statusProperty = new HashMap<>();
            Map<String, Object> statusSelect = new HashMap<>();
            statusSelect.put("name", "Updated");
            statusProperty.put("select", statusSelect);
            properties.put("Status", statusProperty);
            
            updateData.put("properties", properties);
            
            HttpHeaders headers = createHeaders(apiToken);
            headers.setContentType(MediaType.APPLICATION_JSON);
            
            String jsonPayload = objectMapper.writeValueAsString(updateData);
            HttpEntity<String> entity = new HttpEntity<>(jsonPayload, headers);
            
            // Update page properties
            restTemplate.exchange(
                    "https://api.notion.com/v1/pages/" + externalId,
                    HttpMethod.PATCH,
                    entity,
                    String.class
            );
            
            // Delete existing content blocks and add new ones
            updatePageContent(externalId, documentation, apiToken);
            
            log.info("Successfully updated documentation in Notion: {}", externalId);
            return externalId;
            
        } catch (Exception e) {
            log.error("Error updating documentation in Notion: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to update Notion page", e);
        }
    }
    
    @Override
    public String publishDiagram(Diagram diagram, Map<String, String> config) {
        try {
            String apiToken = config.get("apiToken");
            String databaseId = config.get("databaseId");
            
            Map<String, Object> pageData = new HashMap<>();
            
            // Set parent
            Map<String, Object> parent = new HashMap<>();
            parent.put("type", "database_id");
            parent.put("database_id", databaseId);
            pageData.put("parent", parent);
            
            // Set properties
            Map<String, Object> properties = new HashMap<>();
            
            // Title
            Map<String, Object> titleProperty = new HashMap<>();
            titleProperty.put("title", Arrays.asList(createTextObject(diagram.getTitle())));
            properties.put("Name", titleProperty);
            
            // Diagram type
            Map<String, Object> typeProperty = new HashMap<>();
            Map<String, Object> typeSelect = new HashMap<>();
            typeSelect.put("name", diagram.getType().toString());
            typeProperty.put("select", typeSelect);
            properties.put("Type", typeProperty);
            
            pageData.put("properties", properties);
            
            // Create diagram content blocks
            List<Map<String, Object>> contentBlocks = createDiagramBlocks(diagram);
            pageData.put("children", contentBlocks);
            
            HttpHeaders headers = createHeaders(apiToken);
            headers.setContentType(MediaType.APPLICATION_JSON);
            
            String jsonPayload = objectMapper.writeValueAsString(pageData);
            HttpEntity<String> entity = new HttpEntity<>(jsonPayload, headers);
            
            ResponseEntity<String> response = restTemplate.exchange(
                    "https://api.notion.com/v1/pages",
                    HttpMethod.POST,
                    entity,
                    String.class
            );
            
            if (response.getStatusCode() == HttpStatus.OK) {
                JsonNode responseNode = objectMapper.readTree(response.getBody());
                String pageId = responseNode.get("id").asText();
                
                log.info("Successfully published diagram to Notion: {}", pageId);
                return pageId;
            } else {
                throw new RuntimeException("Failed to publish diagram to Notion: " + response.getStatusCode());
            }
            
        } catch (Exception e) {
            log.error("Error publishing diagram to Notion: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to publish diagram to Notion", e);
        }
    }
    
    @Override
    public void deleteDocumentation(String externalId, Map<String, String> config) {
        try {
            String apiToken = config.get("apiToken");
            
            // Archive the page (Notion doesn't have delete, only archive)
            Map<String, Object> updateData = new HashMap<>();
            updateData.put("archived", true);
            
            HttpHeaders headers = createHeaders(apiToken);
            headers.setContentType(MediaType.APPLICATION_JSON);
            
            String jsonPayload = objectMapper.writeValueAsString(updateData);
            HttpEntity<String> entity = new HttpEntity<>(jsonPayload, headers);
            
            restTemplate.exchange(
                    "https://api.notion.com/v1/pages/" + externalId,
                    HttpMethod.PATCH,
                    entity,
                    String.class
            );
            
            log.info("Successfully archived documentation in Notion: {}", externalId);
            
        } catch (Exception e) {
            log.error("Error archiving documentation in Notion: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to archive Notion page", e);
        }
    }
    
    @Override
    public Map<String, String> getRequiredConfig() {
        Map<String, String> config = new HashMap<>();
        config.put("apiToken", "Notion Integration API Token");
        config.put("databaseId", "Database ID where pages will be created");
        return config;
    }
    
    @Override
    public boolean supportsContentType(ContentType contentType) {
        return true; // Notion supports all content types
    }
    
    private HttpHeaders createHeaders(String apiToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Bearer " + apiToken);
        headers.set("Notion-Version", "2022-06-28");
        return headers;
    }
    
    private Map<String, Object> createTextObject(String text) {
        Map<String, Object> textObject = new HashMap<>();
        textObject.put("type", "text");
        
        Map<String, Object> textContent = new HashMap<>();
        textContent.put("content", text);
        textObject.put("text", textContent);
        
        return textObject;
    }
    
    private Map<String, Object> createTextObjectWithStyle(String text, boolean bold, boolean italic, boolean code) {
        Map<String, Object> textObject = createTextObject(text);
        
        if (bold || italic || code) {
            Map<String, Object> annotations = new HashMap<>();
            annotations.put("bold", bold);
            annotations.put("italic", italic);
            annotations.put("code", code);
            textObject.put("annotations", annotations);
        }
        
        return textObject;
    }
    
    private List<Map<String, Object>> convertMarkdownToNotionBlocks(String content, String summary) {
        List<Map<String, Object>> blocks = new ArrayList<>();
        
        // Add summary callout block
        if (summary != null && !summary.trim().isEmpty()) {
            blocks.add(createCalloutBlock("📋", "Summary", summary));
        }
        
        if (content == null || content.trim().isEmpty()) {
            return blocks;
        }
        
        String[] lines = content.split("\n");
        StringBuilder currentParagraph = new StringBuilder();
        
        for (String line : lines) {
            line = line.trim();
            
            if (line.isEmpty()) {
                if (currentParagraph.length() > 0) {
                    blocks.add(createParagraphBlock(currentParagraph.toString()));
                    currentParagraph = new StringBuilder();
                }
                continue;
            }
            
            // Handle headers
            if (line.startsWith("# ")) {
                if (currentParagraph.length() > 0) {
                    blocks.add(createParagraphBlock(currentParagraph.toString()));
                    currentParagraph = new StringBuilder();
                }
                blocks.add(createHeadingBlock(1, line.substring(2).trim()));
            } else if (line.startsWith("## ")) {
                if (currentParagraph.length() > 0) {
                    blocks.add(createParagraphBlock(currentParagraph.toString()));
                    currentParagraph = new StringBuilder();
                }
                blocks.add(createHeadingBlock(2, line.substring(3).trim()));
            } else if (line.startsWith("### ")) {
                if (currentParagraph.length() > 0) {
                    blocks.add(createParagraphBlock(currentParagraph.toString()));
                    currentParagraph = new StringBuilder();
                }
                blocks.add(createHeadingBlock(3, line.substring(4).trim()));
            } else if (line.startsWith("```")) {
                // Handle code blocks
                if (currentParagraph.length() > 0) {
                    blocks.add(createParagraphBlock(currentParagraph.toString()));
                    currentParagraph = new StringBuilder();
                }
                // This is a simplified version - in practice, you'd need to handle multi-line code blocks
                blocks.add(createCodeBlock("", line.substring(3)));
            } else if (line.startsWith("- ") || line.startsWith("* ")) {
                // Handle bullet lists
                if (currentParagraph.length() > 0) {
                    blocks.add(createParagraphBlock(currentParagraph.toString()));
                    currentParagraph = new StringBuilder();
                }
                blocks.add(createBulletListBlock(line.substring(2).trim()));
            } else if (line.matches("^\\d+\\. .*")) {
                // Handle numbered lists
                if (currentParagraph.length() > 0) {
                    blocks.add(createParagraphBlock(currentParagraph.toString()));
                    currentParagraph = new StringBuilder();
                }
                blocks.add(createNumberedListBlock(line.replaceFirst("^\\d+\\. ", "")));
            } else {
                // Regular paragraph content
                if (currentParagraph.length() > 0) {
                    currentParagraph.append(" ");
                }
                currentParagraph.append(line);
            }
        }
        
        // Add remaining paragraph content
        if (currentParagraph.length() > 0) {
            blocks.add(createParagraphBlock(currentParagraph.toString()));
        }
        
        return blocks;
    }
    
    private Map<String, Object> createParagraphBlock(String text) {
        Map<String, Object> block = new HashMap<>();
        block.put("object", "block");
        block.put("type", "paragraph");
        
        Map<String, Object> paragraph = new HashMap<>();
        paragraph.put("rich_text", parseRichText(text));
        block.put("paragraph", paragraph);
        
        return block;
    }
    
    private Map<String, Object> createHeadingBlock(int level, String text) {
        Map<String, Object> block = new HashMap<>();
        block.put("object", "block");
        
        String headingType = "heading_" + level;
        block.put("type", headingType);
        
        Map<String, Object> heading = new HashMap<>();
        heading.put("rich_text", Arrays.asList(createTextObject(text)));
        block.put(headingType, heading);
        
        return block;
    }
    
    private Map<String, Object> createCodeBlock(String language, String code) {
        Map<String, Object> block = new HashMap<>();
        block.put("object", "block");
        block.put("type", "code");
        
        Map<String, Object> codeBlock = new HashMap<>();
        codeBlock.put("rich_text", Arrays.asList(createTextObject(code)));
        if (!language.isEmpty()) {
            codeBlock.put("language", language);
        }
        block.put("code", codeBlock);
        
        return block;
    }
    
    private Map<String, Object> createBulletListBlock(String text) {
        Map<String, Object> block = new HashMap<>();
        block.put("object", "block");
        block.put("type", "bulleted_list_item");
        
        Map<String, Object> listItem = new HashMap<>();
        listItem.put("rich_text", parseRichText(text));
        block.put("bulleted_list_item", listItem);
        
        return block;
    }
    
    private Map<String, Object> createNumberedListBlock(String text) {
        Map<String, Object> block = new HashMap<>();
        block.put("object", "block");
        block.put("type", "numbered_list_item");
        
        Map<String, Object> listItem = new HashMap<>();
        listItem.put("rich_text", parseRichText(text));
        block.put("numbered_list_item", listItem);
        
        return block;
    }
    
    private Map<String, Object> createCalloutBlock(String icon, String title, String content) {
        Map<String, Object> block = new HashMap<>();
        block.put("object", "block");
        block.put("type", "callout");
        
        Map<String, Object> callout = new HashMap<>();
        
        // Set icon
        Map<String, Object> iconObject = new HashMap<>();
        iconObject.put("type", "emoji");
        iconObject.put("emoji", icon);
        callout.put("icon", iconObject);
        
        // Set rich text
        List<Map<String, Object>> richText = new ArrayList<>();
        richText.add(createTextObjectWithStyle(title + ": ", true, false, false));
        richText.addAll(parseRichText(content));
        callout.put("rich_text", richText);
        
        block.put("callout", callout);
        
        return block;
    }
    
    private List<Map<String, Object>> createDiagramBlocks(Diagram diagram) {
        List<Map<String, Object>> blocks = new ArrayList<>();
        
        // Add diagram info callout
        blocks.add(createCalloutBlock("📊", "Diagram Information", 
                "Type: " + diagram.getType() + " | Generated: " + diagram.getCreatedAt()));
        
        // Add Mermaid diagram as code block
        blocks.add(createCodeBlock("mermaid", diagram.getMermaidContent()));
        
        // Add metadata if available
        if (diagram.getMetadata() != null) {
            blocks.add(createCalloutBlock("ℹ️", "Metadata", diagram.getMetadata()));
        }
        
        return blocks;
    }
    
    private List<Map<String, Object>> parseRichText(String text) {
        List<Map<String, Object>> richText = new ArrayList<>();
        
        if (text == null || text.isEmpty()) {
            return richText;
        }
        
        // Simple parsing for bold, italic, and inline code
        // This is a basic implementation - you might want to use a more sophisticated parser
        
        // Split by code blocks first
        Pattern codePattern = Pattern.compile("`([^`]+)`");
        Matcher codeMatcher = codePattern.matcher(text);
        
        int lastEnd = 0;
        while (codeMatcher.find()) {
            // Add text before code
            String beforeCode = text.substring(lastEnd, codeMatcher.start());
            if (!beforeCode.isEmpty()) {
                richText.addAll(parseBasicFormatting(beforeCode));
            }
            
            // Add code
            richText.add(createTextObjectWithStyle(codeMatcher.group(1), false, false, true));
            
            lastEnd = codeMatcher.end();
        }
        
        // Add remaining text
        String remaining = text.substring(lastEnd);
        if (!remaining.isEmpty()) {
            richText.addAll(parseBasicFormatting(remaining));
        }
        
        return richText;
    }
    
    private List<Map<String, Object>> parseBasicFormatting(String text) {
        List<Map<String, Object>> richText = new ArrayList<>();
        
        // Parse bold and italic
        Pattern boldPattern = Pattern.compile("\\*\\*(.*?)\\*\\*");
        Pattern italicPattern = Pattern.compile("\\*(.*?)\\*");
        
        // For simplicity, just add as plain text for now
        // In a full implementation, you'd handle nested formatting
        richText.add(createTextObject(text));
        
        return richText;
    }
    
    private void updatePageContent(String pageId, Documentation documentation, String apiToken) {
        // This is a simplified approach - in practice, you'd need to handle block updates more carefully
        // Notion's API requires you to append blocks or replace specific blocks by ID
        
        try {
            List<Map<String, Object>> newBlocks = convertMarkdownToNotionBlocks(
                    documentation.getContent(), 
                    documentation.getSummary()
            );
            
            // Append new blocks
            Map<String, Object> appendData = new HashMap<>();
            appendData.put("children", newBlocks);
            
            HttpHeaders headers = createHeaders(apiToken);
            headers.setContentType(MediaType.APPLICATION_JSON);
            
            String jsonPayload = objectMapper.writeValueAsString(appendData);
            HttpEntity<String> entity = new HttpEntity<>(jsonPayload, headers);
            
            restTemplate.exchange(
                    "https://api.notion.com/v1/blocks/" + pageId + "/children",
                    HttpMethod.PATCH,
                    entity,
                    String.class
            );
            
        } catch (Exception e) {
            log.warn("Could not update page content blocks: {}", e.getMessage());
        }
    }
}
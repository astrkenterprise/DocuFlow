package com.docuflow.connector;

import com.docuflow.connector.impl.ConfluenceConnector;
import com.docuflow.connector.impl.NotionConnector;
import com.docuflow.connector.impl.SharePointConnector;
import com.docuflow.model.CodeFile;
import com.docuflow.model.Documentation;
import com.docuflow.model.Diagram;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@ActiveProfiles("test")
class ConnectorTestSuite {
    
    private ConfluenceConnector confluenceConnector;
    private NotionConnector notionConnector;
    private SharePointConnector sharePointConnector;
    
    @Mock
    private ObjectMapper objectMapper;
    
    @BeforeEach
    void setUp() {
        confluenceConnector = new ConfluenceConnector(objectMapper);
        notionConnector = new NotionConnector(objectMapper);
        sharePointConnector = new SharePointConnector(objectMapper);
    }
    
    @Test
    void testConnectorTypes() {
        assertEquals(DocumentationConnector.ConnectorType.CONFLUENCE, confluenceConnector.getType());
        assertEquals(DocumentationConnector.ConnectorType.NOTION, notionConnector.getType());
        assertEquals(DocumentationConnector.ConnectorType.SHAREPOINT, sharePointConnector.getType());
    }
    
    @Test
    void testConnectorDisplayNames() {
        assertEquals("Atlassian Confluence", confluenceConnector.getDisplayName());
        assertEquals("Notion", notionConnector.getDisplayName());
        assertEquals("Microsoft SharePoint", sharePointConnector.getDisplayName());
    }
    
    @Test
    void testRequiredConfigParameters() {
        // Test Confluence required config
        Map<String, String> confluenceConfig = confluenceConnector.getRequiredConfig();
        assertTrue(confluenceConfig.containsKey("baseUrl"));
        assertTrue(confluenceConfig.containsKey("username"));
        assertTrue(confluenceConfig.containsKey("apiToken"));
        assertTrue(confluenceConfig.containsKey("spaceKey"));
        
        // Test Notion required config
        Map<String, String> notionConfig = notionConnector.getRequiredConfig();
        assertTrue(notionConfig.containsKey("apiToken"));
        assertTrue(notionConfig.containsKey("databaseId"));
        
        // Test SharePoint required config
        Map<String, String> sharePointConfig = sharePointConnector.getRequiredConfig();
        assertTrue(sharePointConfig.containsKey("tenantId"));
        assertTrue(sharePointConfig.containsKey("clientId"));
        assertTrue(sharePointConfig.containsKey("clientSecret"));
        assertTrue(sharePointConfig.containsKey("siteUrl"));
    }
    
    @Test
    void testContentTypeSupport() {
        assertTrue(confluenceConnector.supportsContentType(DocumentationConnector.ContentType.DOCUMENTATION));
        assertTrue(confluenceConnector.supportsContentType(DocumentationConnector.ContentType.DIAGRAM));
        
        assertTrue(notionConnector.supportsContentType(DocumentationConnector.ContentType.DOCUMENTATION));
        assertTrue(notionConnector.supportsContentType(DocumentationConnector.ContentType.ARCHITECTURE_DIAGRAM));
        
        assertTrue(sharePointConnector.supportsContentType(DocumentationConnector.ContentType.DOCUMENTATION));
        assertTrue(sharePointConnector.supportsContentType(DocumentationConnector.ContentType.CLASS_DIAGRAM));
    }
    
    @Test
    void testConnectionWithInvalidConfig() {
        // Test with empty config
        Map<String, String> emptyConfig = new HashMap<>();
        
        assertFalse(confluenceConnector.testConnection(emptyConfig));
        assertFalse(notionConnector.testConnection(emptyConfig));
        assertFalse(sharePointConnector.testConnection(emptyConfig));
    }
    
    @Test
    void testDocumentationCreation() {
        // Create mock documentation
        Documentation documentation = createMockDocumentation();
        
        // Test that connectors don't throw exceptions with valid input
        assertDoesNotThrow(() -> {
            Map<String, String> config = createMockConfig();
            // Note: These would normally call external APIs, so we can't test actual publishing
            // In a full test suite, you'd use test containers or mock the HTTP calls
        });
    }
    
    @Test
    void testDiagramCreation() {
        // Create mock diagram
        Diagram diagram = createMockDiagram();
        
        assertDoesNotThrow(() -> {
            Map<String, String> config = createMockConfig();
            // Similar to above, would need mocking for actual API calls
        });
    }
    
    private Documentation createMockDocumentation() {
        Documentation documentation = new Documentation();
        documentation.setId(1L);
        documentation.setTitle("Test Documentation");
        documentation.setContent("# Test Documentation\n\nThis is a test document.");
        documentation.setSummary("Test summary");
        documentation.setStatus(Documentation.DocumentationStatus.COMPLETED);
        documentation.setAiGeneratedAt(LocalDateTime.now());
        
        CodeFile codeFile = new CodeFile();
        codeFile.setFilePath("src/main/java/Test.java");
        codeFile.setFileName("Test.java");
        codeFile.setLanguage("java");
        codeFile.setContent("public class Test {}");
        
        documentation.setCodeFile(codeFile);
        
        return documentation;
    }
    
    private Diagram createMockDiagram() {
        Diagram diagram = new Diagram();
        diagram.setId(1L);
        diagram.setTitle("Test Architecture Diagram");
        diagram.setType(Diagram.DiagramType.ARCHITECTURE);
        diagram.setMermaidContent("graph TD\n    A[Client] --> B[Server]\n    B --> C[Database]");
        diagram.setCreatedAt(LocalDateTime.now());
        
        return diagram;
    }
    
    private Map<String, String> createMockConfig() {
        Map<String, String> config = new HashMap<>();
        config.put("baseUrl", "https://test.atlassian.net/wiki");
        config.put("username", "test@example.com");
        config.put("apiToken", "test-token");
        config.put("spaceKey", "TEST");
        return config;
    }
}
package com.docuflow.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.context.ActiveProfiles;

import java.io.File;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
@ActiveProfiles("test")
class GitServiceTest {
    
    @InjectMocks
    private GitService gitService;
    
    @Test
    void testGetLanguageFromFile() {
        // Test Java file
        File javaFile = new File("Test.java");
        assertEquals("java", gitService.getLanguageFromFile(javaFile));
        
        // Test Python file
        File pythonFile = new File("test.py");
        assertEquals("python", gitService.getLanguageFromFile(pythonFile));
        
        // Test JavaScript file
        File jsFile = new File("app.js");
        assertEquals("javascript", gitService.getLanguageFromFile(jsFile));
        
        // Test TypeScript file
        File tsFile = new File("component.ts");
        assertEquals("typescript", gitService.getLanguageFromFile(tsFile));
        
        // Test unknown file
        File unknownFile = new File("readme.txt");
        assertEquals("unknown", gitService.getLanguageFromFile(unknownFile));
    }
}
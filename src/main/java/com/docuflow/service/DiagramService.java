package com.docuflow.service;

import com.docuflow.model.*;
import com.docuflow.repository.DiagramRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.theokanning.openai.completion.chat.ChatCompletionRequest;
import com.theokanning.openai.completion.chat.ChatMessage;
import com.theokanning.openai.completion.chat.ChatMessageRole;
import com.theokanning.openai.service.OpenAiService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DiagramService {
    
    private final OpenAiService openAiService;
    private final DiagramRepository diagramRepository;
    private final CodeAnalysisService codeAnalysisService;
    private final ObjectMapper objectMapper;
    private final OfflineDiagramService offlineDiagramService;
    private final ComplianceService complianceService;
    
    @Value("${docuflow.openai.model}")
    private String model;
    
    @Value("${docuflow.openai.max-tokens}")
    private int maxTokens;
    
    @Async
    @Transactional
    public CompletableFuture<Diagram> generateArchitectureDiagram(Repository repository) {
        var organization = repository.getOrganization();
        
        // Check compliance requirements
        if (complianceService.isOfflineModeRequired(organization) || !complianceService.isAiProcessingAllowed(organization)) {
            log.info("Using offline diagram generation for repository: {} due to compliance requirements", repository.getName());
            complianceService.auditLog(organization.getName(), "OFFLINE_DIAGRAM", 
                    "Generated offline architecture diagram for repository: " + repository.getName());
            return offlineDiagramService.generateOfflineArchitectureDiagram(repository);
        }
        
        if (openAiService == null) {
            log.warn("OpenAI service not configured, falling back to offline diagram generation");
            return offlineDiagramService.generateOfflineArchitectureDiagram(repository);
        }
        
        try {
            log.info("Generating AI-powered architecture diagram for repository: {}", repository.getName());
            complianceService.auditLog(organization.getName(), "AI_DIAGRAM", 
                    "Generated AI architecture diagram for repository: " + repository.getName());
            
            // Analyze all code files in the repository
            List<CodeFile> codeFiles = getAllCodeFilesFromRepository(repository);
            Map<String, Object> repositoryAnalysis = analyzeRepositoryStructure(codeFiles);
            
            // Generate Mermaid diagram using AI
            String mermaidContent = generateArchitectureMermaid(repository, repositoryAnalysis);
            
            // Create and save diagram
            Diagram diagram = new Diagram();
            diagram.setRepository(repository);
            diagram.setType(Diagram.DiagramType.ARCHITECTURE);
            diagram.setTitle(repository.getName() + " - Architecture Overview");
            diagram.setMermaidContent(mermaidContent);
            diagram.setMetadata(objectMapper.writeValueAsString(repositoryAnalysis));
            
            diagram = diagramRepository.save(diagram);
            
            log.info("Successfully generated architecture diagram for repository: {}", repository.getName());
            return CompletableFuture.completedFuture(diagram);
            
        } catch (Exception e) {
            log.error("Error generating architecture diagram for repository {}: {}", repository.getName(), e.getMessage(), e);
            throw new RuntimeException("Failed to generate architecture diagram", e);
        }
    }
    
    @Async
    @Transactional
    public CompletableFuture<Diagram> generateClassDiagram(Branch branch) {
        var organization = branch.getRepository().getOrganization();
        
        // Check compliance requirements
        if (complianceService.isOfflineModeRequired(organization) || !complianceService.isAiProcessingAllowed(organization)) {
            log.info("Using offline class diagram generation for branch: {} due to compliance requirements", branch.getName());
            complianceService.auditLog(organization.getName(), "OFFLINE_DIAGRAM", 
                    "Generated offline class diagram for branch: " + branch.getName());
            return offlineDiagramService.generateOfflineClassDiagram(branch);
        }
        
        if (openAiService == null) {
            log.warn("OpenAI service not configured, falling back to offline diagram generation");
            return offlineDiagramService.generateOfflineClassDiagram(branch);
        }
        
        try {
            log.info("Generating AI-powered class diagram for branch: {} in repository: {}", 
                    branch.getName(), branch.getRepository().getName());
            complianceService.auditLog(organization.getName(), "AI_DIAGRAM", 
                    "Generated AI class diagram for branch: " + branch.getName());
            
            // Get code files and analyze classes
            List<CodeFile> codeFiles = branch.getCodeFiles();
            Map<String, Object> classAnalysis = analyzeClasses(codeFiles);
            
            // Generate Mermaid class diagram
            String mermaidContent = generateClassMermaid(branch, classAnalysis);
            
            // Create and save diagram
            Diagram diagram = new Diagram();
            diagram.setRepository(branch.getRepository());
            diagram.setBranch(branch);
            diagram.setType(Diagram.DiagramType.CLASS);
            diagram.setTitle(branch.getRepository().getName() + " - Class Diagram (" + branch.getName() + ")");
            diagram.setMermaidContent(mermaidContent);
            diagram.setMetadata(objectMapper.writeValueAsString(classAnalysis));
            
            diagram = diagramRepository.save(diagram);
            
            log.info("Successfully generated class diagram for branch: {}", branch.getName());
            return CompletableFuture.completedFuture(diagram);
            
        } catch (Exception e) {
            log.error("Error generating class diagram for branch {}: {}", branch.getName(), e.getMessage(), e);
            throw new RuntimeException("Failed to generate class diagram", e);
        }
    }
    
    @Async
    @Transactional
    public CompletableFuture<Diagram> generateERDiagram(Repository repository) {
        var organization = repository.getOrganization();
        
        // Check compliance requirements
        if (complianceService.isOfflineModeRequired(organization) || !complianceService.isAiProcessingAllowed(organization)) {
            log.info("Using offline ER diagram generation for repository: {} due to compliance requirements", repository.getName());
            complianceService.auditLog(organization.getName(), "OFFLINE_DIAGRAM", 
                    "Generated offline ER diagram for repository: " + repository.getName());
            return offlineDiagramService.generateOfflineERDiagram(repository);
        }
        
        if (openAiService == null) {
            log.warn("OpenAI service not configured, falling back to offline diagram generation");
            return offlineDiagramService.generateOfflineERDiagram(repository);
        }
        
        try {
            log.info("Generating AI-powered ER diagram for repository: {}", repository.getName());
            complianceService.auditLog(organization.getName(), "AI_DIAGRAM", 
                    "Generated AI ER diagram for repository: " + repository.getName());
            
            // Analyze for database entities, models, and relationships
            List<CodeFile> codeFiles = getAllCodeFilesFromRepository(repository);
            Map<String, Object> erAnalysis = analyzeEntityRelationships(codeFiles);
            
            // Generate Mermaid ER diagram
            String mermaidContent = generateERMermaid(repository, erAnalysis);
            
            // Create and save diagram
            Diagram diagram = new Diagram();
            diagram.setRepository(repository);
            diagram.setType(Diagram.DiagramType.ER);
            diagram.setTitle(repository.getName() + " - Entity Relationship Diagram");
            diagram.setMermaidContent(mermaidContent);
            diagram.setMetadata(objectMapper.writeValueAsString(erAnalysis));
            
            diagram = diagramRepository.save(diagram);
            
            log.info("Successfully generated ER diagram for repository: {}", repository.getName());
            return CompletableFuture.completedFuture(diagram);
            
        } catch (Exception e) {
            log.error("Error generating ER diagram for repository {}: {}", repository.getName(), e.getMessage(), e);
            throw new RuntimeException("Failed to generate ER diagram", e);
        }
    }
    
    private String generateArchitectureMermaid(Repository repository, Map<String, Object> analysis) {
        String prompt = String.format("""
            Generate a Mermaid architecture diagram for the following repository analysis:
            
            Repository: %s
            Analysis: %s
            
            Create a comprehensive architecture diagram showing:
            1. Main modules/packages and their relationships
            2. Data flow between components
            3. External dependencies
            4. Key architectural patterns
            
            Use Mermaid flowchart syntax. Make it clear and well-organized.
            Return ONLY the Mermaid code, starting with 'flowchart TD' or similar.
            """, repository.getName(), analysis.toString());
        
        return callOpenAIForDiagram(prompt);
    }
    
    private String generateClassMermaid(Branch branch, Map<String, Object> analysis) {
        String prompt = String.format("""
            Generate a Mermaid class diagram for the following code analysis:
            
            Branch: %s
            Repository: %s
            Class Analysis: %s
            
            Create a class diagram showing:
            1. All classes and their relationships
            2. Key methods and properties
            3. Inheritance and composition relationships
            4. Interfaces and abstract classes
            
            Use Mermaid classDiagram syntax. Focus on the most important classes and relationships.
            Return ONLY the Mermaid code, starting with 'classDiagram'.
            """, branch.getName(), branch.getRepository().getName(), analysis.toString());
        
        return callOpenAIForDiagram(prompt);
    }
    
    private String generateERMermaid(Repository repository, Map<String, Object> analysis) {
        String prompt = String.format("""
            Generate a Mermaid ER diagram for the following entity analysis:
            
            Repository: %s
            Entity Analysis: %s
            
            Create an Entity-Relationship diagram showing:
            1. All entities/tables and their attributes
            2. Primary and foreign keys
            3. Relationships between entities
            4. Cardinality of relationships
            
            Use Mermaid erDiagram syntax. Include the most important entities and relationships.
            Return ONLY the Mermaid code, starting with 'erDiagram'.
            """, repository.getName(), analysis.toString());
        
        return callOpenAIForDiagram(prompt);
    }
    
    private String callOpenAIForDiagram(String prompt) {
        ChatCompletionRequest request = ChatCompletionRequest.builder()
                .model(model)
                .messages(Arrays.asList(
                    new ChatMessage(ChatMessageRole.SYSTEM.value(), 
                        "You are an expert in software architecture and diagram generation. Create clear, accurate Mermaid diagrams."),
                    new ChatMessage(ChatMessageRole.USER.value(), prompt)
                ))
                .maxTokens(maxTokens)
                .temperature(0.2)
                .build();
        
        return openAiService.createChatCompletion(request)
                .getChoices().get(0).getMessage().getContent().trim();
    }
    
    private List<CodeFile> getAllCodeFilesFromRepository(Repository repository) {
        return repository.getBranches().stream()
                .filter(branch -> branch.getName().equals(repository.getDefaultBranch()))
                .findFirst()
                .map(Branch::getCodeFiles)
                .orElse(Collections.emptyList());
    }
    
    private Map<String, Object> analyzeRepositoryStructure(List<CodeFile> codeFiles) {
        Map<String, Object> analysis = new HashMap<>();
        
        // Group files by language
        Map<String, List<CodeFile>> filesByLanguage = codeFiles.stream()
                .collect(Collectors.groupingBy(CodeFile::getLanguage));
        
        // Analyze directory structure
        Map<String, Integer> directoryStructure = codeFiles.stream()
                .collect(Collectors.groupingBy(
                    file -> getDirectoryFromPath(file.getFilePath()),
                    Collectors.collectingAndThen(Collectors.counting(), Long::intValue)
                ));
        
        // Extract all dependencies
        Set<String> allDependencies = codeFiles.stream()
                .flatMap(file -> codeAnalysisService.extractDependencies(file).stream())
                .collect(Collectors.toSet());
        
        analysis.put("languages", filesByLanguage.keySet());
        analysis.put("fileCount", codeFiles.size());
        analysis.put("directoryStructure", directoryStructure);
        analysis.put("dependencies", allDependencies);
        analysis.put("filesByLanguage", filesByLanguage.entrySet().stream()
                .collect(Collectors.toMap(
                    Map.Entry::getKey,
                    entry -> entry.getValue().size()
                )));
        
        return analysis;
    }
    
    private Map<String, Object> analyzeClasses(List<CodeFile> codeFiles) {
        Map<String, Object> analysis = new HashMap<>();
        List<Map<String, Object>> classes = new ArrayList<>();
        
        for (CodeFile codeFile : codeFiles) {
            Map<String, Object> fileAnalysis = codeAnalysisService.analyzeCode(codeFile);
            
            if (fileAnalysis.containsKey("classes")) {
                @SuppressWarnings("unchecked")
                List<String> fileClasses = (List<String>) fileAnalysis.get("classes");
                
                for (String className : fileClasses) {
                    Map<String, Object> classInfo = new HashMap<>();
                    classInfo.put("name", className);
                    classInfo.put("file", codeFile.getFilePath());
                    classInfo.put("language", codeFile.getLanguage());
                    
                    if (fileAnalysis.containsKey("methods")) {
                        @SuppressWarnings("unchecked")
                        List<String> methods = (List<String>) fileAnalysis.get("methods");
                        classInfo.put("methods", methods.stream()
                                .filter(method -> method.startsWith(className + "."))
                                .collect(Collectors.toList()));
                    }
                    
                    classes.add(classInfo);
                }
            }
        }
        
        analysis.put("classes", classes);
        analysis.put("totalClasses", classes.size());
        
        return analysis;
    }
    
    private Map<String, Object> analyzeEntityRelationships(List<CodeFile> codeFiles) {
        Map<String, Object> analysis = new HashMap<>();
        List<Map<String, Object>> entities = new ArrayList<>();
        
        // Look for entity/model files (common patterns)
        for (CodeFile codeFile : codeFiles) {
            if (isEntityFile(codeFile)) {
                Map<String, Object> fileAnalysis = codeAnalysisService.analyzeCode(codeFile);
                
                if (fileAnalysis.containsKey("classes")) {
                    @SuppressWarnings("unchecked")
                    List<String> classes = (List<String>) fileAnalysis.get("classes");
                    
                    for (String className : classes) {
                        Map<String, Object> entity = new HashMap<>();
                        entity.put("name", className);
                        entity.put("file", codeFile.getFilePath());
                        entity.put("type", detectEntityType(codeFile));
                        
                        entities.add(entity);
                    }
                }
            }
        }
        
        analysis.put("entities", entities);
        analysis.put("totalEntities", entities.size());
        
        return analysis;
    }
    
    private boolean isEntityFile(CodeFile codeFile) {
        String filePath = codeFile.getFilePath().toLowerCase();
        String content = codeFile.getContent().toLowerCase();
        
        return filePath.contains("model") || 
               filePath.contains("entity") ||
               filePath.contains("domain") ||
               content.contains("@entity") ||
               content.contains("@table") ||
               content.contains("class.*model") ||
               content.contains("models.model");
    }
    
    private String detectEntityType(CodeFile codeFile) {
        String content = codeFile.getContent().toLowerCase();
        
        if (content.contains("@entity") || content.contains("@table")) {
            return "JPA Entity";
        } else if (content.contains("models.model")) {
            return "Django Model";
        } else if (content.contains("sequelize") || content.contains("mongoose")) {
            return "ORM Model";
        } else {
            return "Domain Model";
        }
    }
    
    private String getDirectoryFromPath(String filePath) {
        int lastSlash = filePath.lastIndexOf('/');
        return lastSlash > 0 ? filePath.substring(0, lastSlash) : "root";
    }
    
    @Transactional(readOnly = true)
    public List<Diagram> findByRepositoryId(Long repositoryId) {
        return diagramRepository.findByRepositoryId(repositoryId);
    }
    
    @Transactional(readOnly = true)
    public List<Diagram> findByType(Diagram.DiagramType type) {
        return diagramRepository.findByType(type);
    }
    
    @Transactional
    public void deleteDiagram(Long diagramId) {
        diagramRepository.deleteById(diagramId);
    }
}
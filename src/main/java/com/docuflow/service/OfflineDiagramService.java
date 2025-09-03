package com.docuflow.service;

import com.docuflow.model.*;
import com.docuflow.repository.DiagramRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * Offline diagram generation service for compliance environments
 * Generates diagrams using local code analysis without external AI services
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OfflineDiagramService {
    
    private final DiagramRepository diagramRepository;
    private final CodeAnalysisService codeAnalysisService;
    private final ObjectMapper objectMapper;
    
    @Value("${docuflow.compliance.offline-mode:false}")
    private boolean offlineMode;
    
    @Async
    @Transactional
    public CompletableFuture<Diagram> generateOfflineArchitectureDiagram(Repository repository) {
        try {
            log.info("Generating offline architecture diagram for repository: {}", repository.getName());
            
            // Get all code files from the default branch
            List<CodeFile> codeFiles = getAllCodeFilesFromRepository(repository);
            
            // Analyze repository structure
            Map<String, Object> repositoryAnalysis = analyzeRepositoryStructureOffline(codeFiles);
            
            // Generate Mermaid diagram using templates
            String mermaidContent = generateArchitectureMermaidOffline(repository, repositoryAnalysis);
            
            // Create and save diagram
            Diagram diagram = new Diagram();
            diagram.setRepository(repository);
            diagram.setType(Diagram.DiagramType.ARCHITECTURE);
            diagram.setTitle(repository.getName() + " - Architecture Overview (Offline)");
            diagram.setMermaidContent(mermaidContent);
            diagram.setMetadata(objectMapper.writeValueAsString(repositoryAnalysis));
            
            diagram = diagramRepository.save(diagram);
            
            log.info("Successfully generated offline architecture diagram for repository: {}", repository.getName());
            return CompletableFuture.completedFuture(diagram);
            
        } catch (Exception e) {
            log.error("Error generating offline architecture diagram for repository {}: {}", repository.getName(), e.getMessage(), e);
            throw new RuntimeException("Failed to generate offline architecture diagram", e);
        }
    }
    
    @Async
    @Transactional
    public CompletableFuture<Diagram> generateOfflineClassDiagram(Branch branch) {
        try {
            log.info("Generating offline class diagram for branch: {} in repository: {}", 
                    branch.getName(), branch.getRepository().getName());
            
            // Get code files and analyze classes
            List<CodeFile> codeFiles = branch.getCodeFiles();
            Map<String, Object> classAnalysis = analyzeClassesOffline(codeFiles);
            
            // Generate Mermaid class diagram
            String mermaidContent = generateClassMermaidOffline(branch, classAnalysis);
            
            // Create and save diagram
            Diagram diagram = new Diagram();
            diagram.setRepository(branch.getRepository());
            diagram.setBranch(branch);
            diagram.setType(Diagram.DiagramType.CLASS);
            diagram.setTitle(branch.getRepository().getName() + " - Class Diagram (" + branch.getName() + ") (Offline)");
            diagram.setMermaidContent(mermaidContent);
            diagram.setMetadata(objectMapper.writeValueAsString(classAnalysis));
            
            diagram = diagramRepository.save(diagram);
            
            log.info("Successfully generated offline class diagram for branch: {}", branch.getName());
            return CompletableFuture.completedFuture(diagram);
            
        } catch (Exception e) {
            log.error("Error generating offline class diagram for branch {}: {}", branch.getName(), e.getMessage(), e);
            throw new RuntimeException("Failed to generate offline class diagram", e);
        }
    }
    
    @Async
    @Transactional
    public CompletableFuture<Diagram> generateOfflineERDiagram(Repository repository) {
        try {
            log.info("Generating offline ER diagram for repository: {}", repository.getName());
            
            // Analyze for database entities and models
            List<CodeFile> codeFiles = getAllCodeFilesFromRepository(repository);
            Map<String, Object> erAnalysis = analyzeEntityRelationshipsOffline(codeFiles);
            
            // Generate Mermaid ER diagram
            String mermaidContent = generateERMermaidOffline(repository, erAnalysis);
            
            // Create and save diagram
            Diagram diagram = new Diagram();
            diagram.setRepository(repository);
            diagram.setType(Diagram.DiagramType.ER);
            diagram.setTitle(repository.getName() + " - Entity Relationship Diagram (Offline)");
            diagram.setMermaidContent(mermaidContent);
            diagram.setMetadata(objectMapper.writeValueAsString(erAnalysis));
            
            diagram = diagramRepository.save(diagram);
            
            log.info("Successfully generated offline ER diagram for repository: {}", repository.getName());
            return CompletableFuture.completedFuture(diagram);
            
        } catch (Exception e) {
            log.error("Error generating offline ER diagram for repository {}: {}", repository.getName(), e.getMessage(), e);
            throw new RuntimeException("Failed to generate offline ER diagram", e);
        }
    }
    
    private String generateArchitectureMermaidOffline(Repository repository, Map<String, Object> analysis) {
        StringBuilder mermaid = new StringBuilder();
        mermaid.append("flowchart TD\n");
        
        // Get directory structure
        @SuppressWarnings("unchecked")
        Map<String, Integer> directoryStructure = (Map<String, Integer>) analysis.get("directoryStructure");
        
        @SuppressWarnings("unchecked")
        Map<String, Integer> filesByLanguage = (Map<String, Integer>) analysis.get("filesByLanguage");
        
        // Create nodes for main directories
        Set<String> addedNodes = new HashSet<>();
        int nodeCounter = 1;
        
        // Add main application node
        String appNode = "A" + nodeCounter++;
        mermaid.append("    ").append(appNode).append("[\"📱 ").append(repository.getName()).append("\"]\n");
        addedNodes.add("root");
        
        // Add directory nodes
        Map<String, String> dirNodeMap = new HashMap<>();
        for (String dir : directoryStructure.keySet()) {
            if (!dir.equals("root")) {
                String nodeId = "A" + nodeCounter++;
                String dirName = getDirectoryDisplayName(dir);
                mermaid.append("    ").append(nodeId).append("[\"📁 ").append(dirName).append("\"]\n");
                dirNodeMap.put(dir, nodeId);
                addedNodes.add(dir);
                
                // Connect to parent or root
                String parentNode = findParentNode(dir, dirNodeMap, appNode);
                mermaid.append("    ").append(parentNode).append(" --> ").append(nodeId).append("\n");
            }
        }
        
        // Add language-specific components
        for (Map.Entry<String, Integer> entry : filesByLanguage.entrySet()) {
            String language = entry.getKey();
            Integer count = entry.getValue();
            
            String nodeId = "L" + nodeCounter++;
            String emoji = getLanguageEmoji(language);
            mermaid.append("    ").append(nodeId).append("[\"").append(emoji).append(" ").append(language.toUpperCase())
                   .append(" (").append(count).append(" files)\"]\n");
            
            // Connect to most relevant directory
            String relevantDir = findRelevantDirectory(language, directoryStructure.keySet());
            String parentNode = dirNodeMap.getOrDefault(relevantDir, appNode);
            mermaid.append("    ").append(parentNode).append(" --> ").append(nodeId).append("\n");
        }
        
        // Add dependencies if available
        @SuppressWarnings("unchecked")
        Set<String> dependencies = (Set<String>) analysis.get("dependencies");
        if (dependencies != null && !dependencies.isEmpty()) {
            String depsNode = "D" + nodeCounter++;
            mermaid.append("    ").append(depsNode).append("[\"🔗 External Dependencies\"]\n");
            mermaid.append("    ").append(appNode).append(" --> ").append(depsNode).append("\n");
            
            // Add some key dependencies
            int depCount = 0;
            for (String dep : dependencies) {
                if (depCount++ >= 3) break; // Limit to 3 dependencies for clarity
                
                String depNode = "DEP" + depCount;
                mermaid.append("    ").append(depNode).append("[\"📦 ").append(getShortDependencyName(dep)).append("\"]\n");
                mermaid.append("    ").append(depsNode).append(" --> ").append(depNode).append("\n");
            }
        }
        
        // Add styling
        mermaid.append("\n    classDef default fill:#e1f5fe,stroke:#0277bd,stroke-width:2px\n");
        mermaid.append("    classDef langNode fill:#f3e5f5,stroke:#7b1fa2,stroke-width:2px\n");
        mermaid.append("    classDef depNode fill:#fff3e0,stroke:#ef6c00,stroke-width:2px\n");
        
        return mermaid.toString();
    }
    
    private String generateClassMermaidOffline(Branch branch, Map<String, Object> analysis) {
        StringBuilder mermaid = new StringBuilder();
        mermaid.append("classDiagram\n");
        
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> classes = (List<Map<String, Object>>) analysis.get("classes");
        
        if (classes != null && !classes.isEmpty()) {
            // Generate class definitions
            for (Map<String, Object> classInfo : classes) {
                String className = (String) classInfo.get("name");
                String language = (String) classInfo.get("language");
                
                mermaid.append("    class ").append(sanitizeClassName(className)).append(" {\n");
                
                // Add methods if available
                if (classInfo.containsKey("methods")) {
                    @SuppressWarnings("unchecked")
                    List<String> methods = (List<String>) classInfo.get("methods");
                    for (String method : methods) {
                        String methodName = extractMethodName(method);
                        mermaid.append("        +").append(methodName).append("()\n");
                    }
                }
                
                // Add generic methods based on language
                switch (language.toLowerCase()) {
                    case "java":
                        mermaid.append("        +toString() String\n");
                        mermaid.append("        +equals(Object) boolean\n");
                        break;
                    case "python":
                        mermaid.append("        +__init__()\n");
                        mermaid.append("        +__str__() str\n");
                        break;
                    case "javascript":
                        mermaid.append("        +constructor()\n");
                        mermaid.append("        +toString() string\n");
                        break;
                }
                
                mermaid.append("    }\n\n");
            }
            
            // Generate relationships (simplified)
            if (classes.size() > 1) {
                // Create basic inheritance/composition relationships
                for (int i = 1; i < Math.min(classes.size(), 4); i++) {
                    String class1 = sanitizeClassName((String) classes.get(0).get("name"));
                    String class2 = sanitizeClassName((String) classes.get(i).get("name"));
                    
                    // Simple heuristic: if names suggest hierarchy, create inheritance
                    if (suggestsInheritance(class1, class2)) {
                        mermaid.append("    ").append(class1).append(" <|-- ").append(class2).append("\n");
                    } else {
                        mermaid.append("    ").append(class1).append(" --> ").append(class2).append(" : uses\n");
                    }
                }
            }
        } else {
            // No classes found, create a simple note
            mermaid.append("    class NoClassesFound {\n");
            mermaid.append("        +note: \"No class definitions detected\"\n");
            mermaid.append("        +suggestion: \"File may contain functions or procedural code\"\n");
            mermaid.append("    }\n");
        }
        
        return mermaid.toString();
    }
    
    private String generateERMermaidOffline(Repository repository, Map<String, Object> analysis) {
        StringBuilder mermaid = new StringBuilder();
        mermaid.append("erDiagram\n");
        
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> entities = (List<Map<String, Object>>) analysis.get("entities");
        
        if (entities != null && !entities.isEmpty()) {
            // Generate entity definitions
            for (Map<String, Object> entity : entities) {
                String entityName = (String) entity.get("name");
                String entityType = (String) entity.get("type");
                
                String cleanName = sanitizeEntityName(entityName);
                mermaid.append("    ").append(cleanName).append(" {\n");
                
                // Add common fields based on entity type
                switch (entityType) {
                    case "JPA Entity":
                        mermaid.append("        bigint id PK \"Primary Key\"\n");
                        mermaid.append("        string name \"Entity Name\"\n");
                        mermaid.append("        timestamp created_at \"Creation Date\"\n");
                        mermaid.append("        timestamp updated_at \"Last Modified\"\n");
                        break;
                    case "Django Model":
                        mermaid.append("        int id PK \"Auto-generated ID\"\n");
                        mermaid.append("        string name \"Model Name\"\n");
                        mermaid.append("        datetime date_created \"Creation Date\"\n");
                        break;
                    default:
                        mermaid.append("        string id PK \"Identifier\"\n");
                        mermaid.append("        string name \"Name\"\n");
                        mermaid.append("        string description \"Description\"\n");
                }
                
                mermaid.append("    }\n\n");
            }
            
            // Generate relationships between entities
            if (entities.size() > 1) {
                for (int i = 0; i < entities.size() - 1; i++) {
                    for (int j = i + 1; j < Math.min(entities.size(), i + 3); j++) {
                        String entity1 = sanitizeEntityName((String) entities.get(i).get("name"));
                        String entity2 = sanitizeEntityName((String) entities.get(j).get("name"));
                        
                        // Create relationships based on naming patterns
                        String relationship = determineRelationship(entity1, entity2);
                        mermaid.append("    ").append(entity1).append(" ").append(relationship).append(" ").append(entity2)
                               .append(" : \"related to\"\n");
                    }
                }
            }
        } else {
            // No entities found
            mermaid.append("    NoEntitiesFound {\n");
            mermaid.append("        string note \"No database entities detected\"\n");
            mermaid.append("        string suggestion \"Consider adding model classes or database schemas\"\n");
            mermaid.append("    }\n");
        }
        
        return mermaid.toString();
    }
    
    // Helper methods for offline analysis
    private List<CodeFile> getAllCodeFilesFromRepository(Repository repository) {
        return repository.getBranches().stream()
                .filter(branch -> branch.getName().equals(repository.getDefaultBranch()))
                .findFirst()
                .map(Branch::getCodeFiles)
                .orElse(Collections.emptyList());
    }
    
    private Map<String, Object> analyzeRepositoryStructureOffline(List<CodeFile> codeFiles) {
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
    
    private Map<String, Object> analyzeClassesOffline(List<CodeFile> codeFiles) {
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
    
    private Map<String, Object> analyzeEntityRelationshipsOffline(List<CodeFile> codeFiles) {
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
    
    // Utility methods
    private String getDirectoryFromPath(String filePath) {
        int lastSlash = filePath.lastIndexOf('/');
        return lastSlash > 0 ? filePath.substring(0, lastSlash) : "root";
    }
    
    private String getDirectoryDisplayName(String dir) {
        String[] parts = dir.split("/");
        return parts[parts.length - 1];
    }
    
    private String findParentNode(String dir, Map<String, String> dirNodeMap, String rootNode) {
        String parent = getParentDirectory(dir);
        return dirNodeMap.getOrDefault(parent, rootNode);
    }
    
    private String getParentDirectory(String dir) {
        int lastSlash = dir.lastIndexOf('/');
        return lastSlash > 0 ? dir.substring(0, lastSlash) : "root";
    }
    
    private String getLanguageEmoji(String language) {
        return switch (language.toLowerCase()) {
            case "java" -> "☕";
            case "python" -> "🐍";
            case "javascript" -> "🟨";
            case "typescript" -> "🔷";
            case "go" -> "🐹";
            case "rust" -> "🦀";
            case "cpp", "c" -> "⚡";
            default -> "📝";
        };
    }
    
    private String findRelevantDirectory(String language, Set<String> directories) {
        // Simple heuristic to find the most relevant directory for a language
        for (String dir : directories) {
            if (dir.toLowerCase().contains("src") || dir.toLowerCase().contains("lib")) {
                return dir;
            }
        }
        return "root";
    }
    
    private String getShortDependencyName(String dep) {
        String[] parts = dep.split("\\.");
        return parts[parts.length - 1];
    }
    
    private String sanitizeClassName(String className) {
        return className.replaceAll("[^a-zA-Z0-9_]", "_");
    }
    
    private String extractMethodName(String fullMethod) {
        String[] parts = fullMethod.split("\\.");
        return parts[parts.length - 1];
    }
    
    private boolean suggestsInheritance(String class1, String class2) {
        return class2.toLowerCase().contains("base") || 
               class2.toLowerCase().contains("abstract") ||
               class1.toLowerCase().contains("impl");
    }
    
    private String sanitizeEntityName(String entityName) {
        return entityName.replaceAll("[^a-zA-Z0-9_]", "_");
    }
    
    private String determineRelationship(String entity1, String entity2) {
        // Simple heuristics for relationship types
        Random random = new Random(entity1.hashCode() + entity2.hashCode());
        String[] relationships = {"||--o{", "}o--||", "||--||", "}o--o{"};
        return relationships[random.nextInt(relationships.length)];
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
    
    public boolean isOfflineModeEnabled() {
        return offlineMode;
    }
}
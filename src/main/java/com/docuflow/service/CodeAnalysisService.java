package com.docuflow.service;

import com.docuflow.model.CodeFile;
import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class CodeAnalysisService {
    
    public Map<String, Object> analyzeCode(CodeFile codeFile) {
        Map<String, Object> analysis = new HashMap<>();
        
        switch (codeFile.getLanguage().toLowerCase()) {
            case "java":
                analysis = analyzeJavaCode(codeFile);
                break;
            case "python":
                analysis = analyzePythonCode(codeFile);
                break;
            case "javascript":
            case "typescript":
                analysis = analyzeJavaScriptCode(codeFile);
                break;
            default:
                analysis = analyzeGenericCode(codeFile);
        }
        
        analysis.put("language", codeFile.getLanguage());
        analysis.put("filePath", codeFile.getFilePath());
        analysis.put("linesOfCode", codeFile.getLinesOfCode());
        
        return analysis;
    }
    
    private Map<String, Object> analyzeJavaCode(CodeFile codeFile) {
        Map<String, Object> analysis = new HashMap<>();
        
        try {
            JavaParser parser = new JavaParser();
            CompilationUnit cu = parser.parse(codeFile.getContent()).getResult().orElse(null);
            
            if (cu != null) {
                List<String> classes = new ArrayList<>();
                List<String> methods = new ArrayList<>();
                List<String> imports = new ArrayList<>();
                
                // Extract package
                cu.getPackageDeclaration().ifPresent(pkg -> 
                    analysis.put("package", pkg.getNameAsString()));
                
                // Extract imports
                cu.getImports().forEach(imp -> 
                    imports.add(imp.getNameAsString()));
                
                // Extract classes and interfaces
                cu.findAll(ClassOrInterfaceDeclaration.class).forEach(cls -> {
                    classes.add(cls.getNameAsString());
                    
                    // Extract methods
                    cls.findAll(MethodDeclaration.class).forEach(method -> 
                        methods.add(cls.getNameAsString() + "." + method.getNameAsString()));
                });
                
                analysis.put("classes", classes);
                analysis.put("methods", methods);
                analysis.put("imports", imports);
                analysis.put("complexity", calculateComplexity(codeFile.getContent()));
            }
            
        } catch (Exception e) {
            log.warn("Error parsing Java code for file {}: {}", codeFile.getFilePath(), e.getMessage());
            return analyzeGenericCode(codeFile);
        }
        
        return analysis;
    }
    
    private Map<String, Object> analyzePythonCode(CodeFile codeFile) {
        Map<String, Object> analysis = new HashMap<>();
        
        String content = codeFile.getContent();
        
        // Extract classes using regex
        Pattern classPattern = Pattern.compile("^class\\s+(\\w+)", Pattern.MULTILINE);
        List<String> classes = extractMatches(classPattern, content);
        
        // Extract functions using regex
        Pattern functionPattern = Pattern.compile("^def\\s+(\\w+)", Pattern.MULTILINE);
        List<String> functions = extractMatches(functionPattern, content);
        
        // Extract imports
        Pattern importPattern = Pattern.compile("^(?:from\\s+\\w+\\s+)?import\\s+(.+)$", Pattern.MULTILINE);
        List<String> imports = extractMatches(importPattern, content);
        
        analysis.put("classes", classes);
        analysis.put("functions", functions);
        analysis.put("imports", imports);
        analysis.put("complexity", calculateComplexity(content));
        
        return analysis;
    }
    
    private Map<String, Object> analyzeJavaScriptCode(CodeFile codeFile) {
        Map<String, Object> analysis = new HashMap<>();
        
        String content = codeFile.getContent();
        
        // Extract functions
        Pattern functionPattern = Pattern.compile("(?:function\\s+(\\w+)|(?:const|let|var)\\s+(\\w+)\\s*=\\s*(?:function|\\())", Pattern.MULTILINE);
        List<String> functions = extractMatches(functionPattern, content);
        
        // Extract classes (ES6)
        Pattern classPattern = Pattern.compile("class\\s+(\\w+)", Pattern.MULTILINE);
        List<String> classes = extractMatches(classPattern, content);
        
        // Extract imports/requires
        Pattern importPattern = Pattern.compile("(?:import\\s+.+\\s+from\\s+['\"](.+)['\"]|require\\(['\"](.+)['\"]\\))", Pattern.MULTILINE);
        List<String> imports = extractMatches(importPattern, content);
        
        analysis.put("classes", classes);
        analysis.put("functions", functions);
        analysis.put("imports", imports);
        analysis.put("complexity", calculateComplexity(content));
        
        return analysis;
    }
    
    private Map<String, Object> analyzeGenericCode(CodeFile codeFile) {
        Map<String, Object> analysis = new HashMap<>();
        
        String content = codeFile.getContent();
        
        analysis.put("complexity", calculateComplexity(content));
        analysis.put("wordCount", content.split("\\s+").length);
        analysis.put("characterCount", content.length());
        
        // Count comments
        int commentLines = countCommentLines(content, codeFile.getLanguage());
        analysis.put("commentLines", commentLines);
        analysis.put("commentRatio", (double) commentLines / codeFile.getLinesOfCode());
        
        return analysis;
    }
    
    private List<String> extractMatches(Pattern pattern, String content) {
        List<String> matches = new ArrayList<>();
        Matcher matcher = pattern.matcher(content);
        
        while (matcher.find()) {
            for (int i = 1; i <= matcher.groupCount(); i++) {
                String group = matcher.group(i);
                if (group != null && !group.trim().isEmpty()) {
                    matches.add(group.trim());
                    break;
                }
            }
        }
        
        return matches;
    }
    
    private int calculateComplexity(String content) {
        // Simple cyclomatic complexity estimation
        int complexity = 1; // Base complexity
        
        // Count decision points
        String[] keywords = {"if", "else", "while", "for", "case", "catch", "&&", "||"};
        for (String keyword : keywords) {
            complexity += countOccurrences(content.toLowerCase(), keyword.toLowerCase());
        }
        
        return complexity;
    }
    
    private int countCommentLines(String content, String language) {
        int commentLines = 0;
        String[] lines = content.split("\n");
        
        for (String line : lines) {
            String trimmedLine = line.trim();
            
            switch (language.toLowerCase()) {
                case "java":
                case "javascript":
                case "typescript":
                case "cpp":
                case "c":
                    if (trimmedLine.startsWith("//") || 
                        trimmedLine.startsWith("/*") || 
                        trimmedLine.startsWith("*") ||
                        trimmedLine.endsWith("*/")) {
                        commentLines++;
                    }
                    break;
                case "python":
                    if (trimmedLine.startsWith("#") || 
                        trimmedLine.startsWith("\"\"\"") || 
                        trimmedLine.startsWith("'''")) {
                        commentLines++;
                    }
                    break;
                default:
                    if (trimmedLine.startsWith("#") || 
                        trimmedLine.startsWith("//")) {
                        commentLines++;
                    }
            }
        }
        
        return commentLines;
    }
    
    private int countOccurrences(String content, String keyword) {
        int count = 0;
        int index = 0;
        
        while ((index = content.indexOf(keyword, index)) != -1) {
            count++;
            index += keyword.length();
        }
        
        return count;
    }
    
    public List<String> extractDependencies(CodeFile codeFile) {
        List<String> dependencies = new ArrayList<>();
        String content = codeFile.getContent();
        
        switch (codeFile.getLanguage().toLowerCase()) {
            case "java":
                Pattern javaImportPattern = Pattern.compile("import\\s+([\\w\\.]+);", Pattern.MULTILINE);
                dependencies = extractMatches(javaImportPattern, content);
                break;
            case "python":
                Pattern pythonImportPattern = Pattern.compile("(?:from\\s+([\\w\\.]+)\\s+import|import\\s+([\\w\\.]+))", Pattern.MULTILINE);
                dependencies = extractMatches(pythonImportPattern, content);
                break;
            case "javascript":
            case "typescript":
                Pattern jsImportPattern = Pattern.compile("(?:import\\s+.+\\s+from\\s+['\"]([^'\"]+)['\"]|require\\(['\"]([^'\"]+)['\"]\\))", Pattern.MULTILINE);
                dependencies = extractMatches(jsImportPattern, content);
                break;
        }
        
        return dependencies.stream().distinct().sorted().toList();
    }
}
package com.docuflow.service;

import com.docuflow.model.*;
import com.docuflow.repository.RepositoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
@Slf4j
public class RepositoryScanner {
    
    private final GitService gitService;
    private final RepositoryRepository repositoryRepository;
    private final CodeFileService codeFileService;
    
    @Value("${docuflow.documentation.supported-languages}")
    private String supportedLanguagesStr;
    
    @Async
    @Transactional
    public CompletableFuture<Void> scanRepository(Long repositoryId) {
        try {
            Repository repository = repositoryRepository.findById(repositoryId)
                    .orElseThrow(() -> new IllegalArgumentException("Repository not found: " + repositoryId));
            
            log.info("Starting scan for repository: {}", repository.getName());
            
            // Update repository status
            repository.setStatus(Repository.RepositoryStatus.SCANNING);
            repositoryRepository.save(repository);
            
            // Clone or update repository
            Git git = gitService.cloneOrUpdateRepository(repository);
            
            // Get all branches
            List<String> branchNames = gitService.getAllBranches(git);
            log.info("Found {} branches for repository: {}", branchNames.size(), repository.getName());
            
            // Process each branch
            for (String branchName : branchNames) {
                processBranch(git, repository, branchName);
            }
            
            // Update repository scan time and status
            repository.setLastScanAt(LocalDateTime.now());
            repository.setLastCommitHash(gitService.getCurrentCommitHash(git));
            repository.setStatus(Repository.RepositoryStatus.ACTIVE);
            repositoryRepository.save(repository);
            
            git.close();
            log.info("Completed scan for repository: {}", repository.getName());
            
        } catch (Exception e) {
            log.error("Error scanning repository {}: {}", repositoryId, e.getMessage(), e);
            
            // Update repository status to ERROR
            repositoryRepository.findById(repositoryId).ifPresent(repo -> {
                repo.setStatus(Repository.RepositoryStatus.ERROR);
                repositoryRepository.save(repo);
            });
        }
        
        return CompletableFuture.completedFuture(null);
    }
    
    private void processBranch(Git git, Repository repository, String branchName) 
            throws GitAPIException, IOException, NoSuchAlgorithmException {
        
        log.info("Processing branch: {} for repository: {}", branchName, repository.getName());
        
        // Checkout branch
        gitService.checkoutBranch(git, branchName);
        String commitHash = gitService.getCurrentCommitHash(git);
        
        // Find or create branch entity
        Branch branch = repository.getBranches().stream()
                .filter(b -> b.getName().equals(branchName))
                .findFirst()
                .orElse(new Branch());
        
        if (branch.getId() == null) {
            branch.setRepository(repository);
            branch.setName(branchName);
        }
        
        // Skip if branch hasn't changed
        if (commitHash.equals(branch.getCommitHash())) {
            log.debug("Branch {} hasn't changed, skipping", branchName);
            return;
        }
        
        branch.setCommitHash(commitHash);
        branch.setLastAnalyzedAt(LocalDateTime.now());
        
        // Get repository path and scan for code files
        Path repositoryPath = gitService.getRepositoryPath(repository);
        List<String> supportedLanguages = Arrays.asList(supportedLanguagesStr.split(","));
        List<File> codeFiles = gitService.getCodeFiles(repositoryPath, supportedLanguages);
        
        log.info("Found {} code files in branch: {}", codeFiles.size(), branchName);
        
        // Process each code file
        for (File file : codeFiles) {
            processCodeFile(file, branch, repositoryPath);
        }
        
        // Save branch (this will cascade to code files)
        if (repository.getBranches() == null) {
            repository.setBranches(List.of(branch));
        } else if (!repository.getBranches().contains(branch)) {
            repository.getBranches().add(branch);
        }
    }
    
    private void processCodeFile(File file, Branch branch, Path repositoryPath) 
            throws IOException, NoSuchAlgorithmException {
        
        String relativePath = repositoryPath.relativize(file.toPath()).toString();
        String content = gitService.readFileContent(file);
        String fileHash = calculateFileHash(content);
        
        // Find existing code file
        CodeFile codeFile = branch.getCodeFiles() != null ? 
                branch.getCodeFiles().stream()
                        .filter(cf -> cf.getFilePath().equals(relativePath))
                        .findFirst()
                        .orElse(new CodeFile()) : 
                new CodeFile();
        
        // Skip if file hasn't changed
        if (fileHash.equals(codeFile.getFileHash())) {
            return;
        }
        
        // Update code file
        if (codeFile.getId() == null) {
            codeFile.setBranch(branch);
            codeFile.setFilePath(relativePath);
            codeFile.setFileName(file.getName());
            codeFile.setLanguage(gitService.getLanguageFromFile(file));
        }
        
        codeFile.setContent(content);
        codeFile.setFileHash(fileHash);
        codeFile.setLinesOfCode(countLines(content));
        
        // Add to branch if new
        if (branch.getCodeFiles() == null) {
            branch.setCodeFiles(List.of(codeFile));
        } else if (!branch.getCodeFiles().contains(codeFile)) {
            branch.getCodeFiles().add(codeFile);
        }
        
        log.debug("Processed code file: {} ({})", relativePath, codeFile.getLanguage());
    }
    
    private String calculateFileHash(String content) throws NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hash = digest.digest(content.getBytes());
        StringBuilder hexString = new StringBuilder();
        
        for (byte b : hash) {
            String hex = Integer.toHexString(0xff & b);
            if (hex.length() == 1) {
                hexString.append('0');
            }
            hexString.append(hex);
        }
        
        return hexString.toString();
    }
    
    private int countLines(String content) {
        if (content == null || content.isEmpty()) {
            return 0;
        }
        return content.split("\r\n|\r|\n").length;
    }
}
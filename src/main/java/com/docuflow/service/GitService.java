package com.docuflow.service;

import com.docuflow.model.Repository;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.io.FileUtils;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.lib.Ref;
import org.eclipse.jgit.transport.SshSessionFactory;
import org.eclipse.jgit.transport.SshTransport;
import org.eclipse.jgit.transport.ssh.jsch.JschConfigSessionFactory;
import org.eclipse.jgit.transport.ssh.jsch.OpenSshConfig;
import org.eclipse.jgit.util.FS;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.Session;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Slf4j
public class GitService {
    
    @Value("${docuflow.git.repositories-path}")
    private String repositoriesPath;
    
    @Value("${docuflow.git.ssh-key-path}")
    private String sshKeyPath;
    
    private final SshSessionFactory sshSessionFactory;
    
    public GitService() {
        this.sshSessionFactory = new JschConfigSessionFactory() {
            @Override
            protected void configure(OpenSshConfig.Host host, Session session) {
                session.setConfig("StrictHostKeyChecking", "no");
            }
            
            @Override
            protected JSch createDefaultJSch(FS fs) throws JSchException {
                JSch defaultJSch = super.createDefaultJSch(fs);
                defaultJSch.addIdentity(sshKeyPath);
                return defaultJSch;
            }
        };
    }
    
    public Git cloneOrUpdateRepository(Repository repository) throws GitAPIException, IOException {
        Path repoPath = getRepositoryPath(repository);
        
        if (Files.exists(repoPath)) {
            return updateExistingRepository(repoPath);
        } else {
            return cloneNewRepository(repository, repoPath);
        }
    }
    
    private Git cloneNewRepository(Repository repository, Path repoPath) throws GitAPIException {
        log.info("Cloning repository: {} to {}", repository.getUrl(), repoPath);
        
        return Git.cloneRepository()
                .setURI(repository.getUrl())
                .setDirectory(repoPath.toFile())
                .setTransportConfigCallback(transport -> {
                    if (transport instanceof SshTransport) {
                        ((SshTransport) transport).setSshSessionFactory(sshSessionFactory);
                    }
                })
                .call();
    }
    
    private Git updateExistingRepository(Path repoPath) throws GitAPIException, IOException {
        log.info("Updating existing repository at: {}", repoPath);
        
        Git git = Git.open(repoPath.toFile());
        git.fetch()
                .setTransportConfigCallback(transport -> {
                    if (transport instanceof SshTransport) {
                        ((SshTransport) transport).setSshSessionFactory(sshSessionFactory);
                    }
                })
                .call();
        
        return git;
    }
    
    public List<String> getAllBranches(Git git) throws GitAPIException {
        List<Ref> branches = git.branchList().call();
        List<Ref> remoteBranches = git.branchList()
                .setListMode(org.eclipse.jgit.api.ListBranchCommand.ListMode.REMOTE)
                .call();
        
        List<String> branchNames = new ArrayList<>();
        
        // Add local branches
        branches.stream()
                .map(ref -> ref.getName().replaceFirst("refs/heads/", ""))
                .forEach(branchNames::add);
        
        // Add remote branches (excluding HEAD)
        remoteBranches.stream()
                .map(ref -> ref.getName().replaceFirst("refs/remotes/origin/", ""))
                .filter(name -> !name.equals("HEAD"))
                .filter(name -> !branchNames.contains(name))
                .forEach(branchNames::add);
        
        return branchNames;
    }
    
    public void checkoutBranch(Git git, String branchName) throws GitAPIException {
        try {
            git.checkout().setName(branchName).call();
        } catch (GitAPIException e) {
            // If local branch doesn't exist, create it from remote
            git.checkout()
                    .setCreateBranch(true)
                    .setName(branchName)
                    .setUpstreamMode(org.eclipse.jgit.api.CreateBranchCommand.SetupUpstreamMode.TRACK)
                    .setStartPoint("origin/" + branchName)
                    .call();
        }
    }
    
    public String getCurrentCommitHash(Git git) throws GitAPIException {
        try {
            return git.getRepository().resolve("HEAD").getName();
        } catch (Exception e) {
            throw new GitAPIException("Failed to resolve HEAD commit", e) {};
        }
    }
    
    public List<File> getCodeFiles(Path repositoryPath, List<String> supportedLanguages) throws IOException {
        if (!Files.exists(repositoryPath)) {
            return new ArrayList<>();
        }
        
        return Files.walk(repositoryPath)
                .filter(Files::isRegularFile)
                .map(Path::toFile)
                .filter(file -> isCodeFile(file, supportedLanguages))
                .filter(file -> !isInIgnoredDirectory(file, repositoryPath))
                .collect(Collectors.toList());
    }
    
    private boolean isCodeFile(File file, List<String> supportedLanguages) {
        String fileName = file.getName().toLowerCase();
        
        return supportedLanguages.stream()
                .anyMatch(lang -> {
                    switch (lang.toLowerCase()) {
                        case "java":
                            return fileName.endsWith(".java");
                        case "python":
                            return fileName.endsWith(".py");
                        case "javascript":
                            return fileName.endsWith(".js") || fileName.endsWith(".jsx");
                        case "typescript":
                            return fileName.endsWith(".ts") || fileName.endsWith(".tsx");
                        case "go":
                            return fileName.endsWith(".go");
                        case "rust":
                            return fileName.endsWith(".rs");
                        case "cpp":
                            return fileName.endsWith(".cpp") || fileName.endsWith(".cc") || fileName.endsWith(".cxx");
                        case "c":
                            return fileName.endsWith(".c") || fileName.endsWith(".h");
                        case "php":
                            return fileName.endsWith(".php");
                        case "ruby":
                            return fileName.endsWith(".rb");
                        case "swift":
                            return fileName.endsWith(".swift");
                        case "kotlin":
                            return fileName.endsWith(".kt") || fileName.endsWith(".kts");
                        default:
                            return false;
                    }
                });
    }
    
    private boolean isInIgnoredDirectory(File file, Path repositoryPath) {
        String relativePath = repositoryPath.relativize(file.toPath()).toString();
        
        return relativePath.contains(".git") ||
               relativePath.contains("node_modules") ||
               relativePath.contains("target") ||
               relativePath.contains("build") ||
               relativePath.contains("dist") ||
               relativePath.contains("__pycache__") ||
               relativePath.contains(".gradle") ||
               relativePath.contains("vendor");
    }
    
    public String getLanguageFromFile(File file) {
        String fileName = file.getName().toLowerCase();
        
        if (fileName.endsWith(".java")) return "java";
        if (fileName.endsWith(".py")) return "python";
        if (fileName.endsWith(".js") || fileName.endsWith(".jsx")) return "javascript";
        if (fileName.endsWith(".ts") || fileName.endsWith(".tsx")) return "typescript";
        if (fileName.endsWith(".go")) return "go";
        if (fileName.endsWith(".rs")) return "rust";
        if (fileName.endsWith(".cpp") || fileName.endsWith(".cc") || fileName.endsWith(".cxx")) return "cpp";
        if (fileName.endsWith(".c") || fileName.endsWith(".h")) return "c";
        if (fileName.endsWith(".php")) return "php";
        if (fileName.endsWith(".rb")) return "ruby";
        if (fileName.endsWith(".swift")) return "swift";
        if (fileName.endsWith(".kt") || fileName.endsWith(".kts")) return "kotlin";
        
        return "unknown";
    }
    
    public Path getRepositoryPath(Repository repository) {
        return Paths.get(repositoriesPath, 
                        repository.getOrganization().getName(), 
                        repository.getName());
    }
    
    public void deleteRepository(Repository repository) throws IOException {
        Path repoPath = getRepositoryPath(repository);
        if (Files.exists(repoPath)) {
            FileUtils.deleteDirectory(repoPath.toFile());
            log.info("Deleted repository directory: {}", repoPath);
        }
    }
    
    public String readFileContent(File file) throws IOException {
        return Files.readString(file.toPath());
    }
}
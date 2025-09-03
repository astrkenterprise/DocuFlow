package com.docuflow.service;

import com.docuflow.model.Branch;
import com.docuflow.model.CodeFile;
import com.docuflow.repository.BranchRepository;
import com.docuflow.repository.CodeFileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class CodeFileService {
    
    private final CodeFileRepository codeFileRepository;
    private final BranchRepository branchRepository;
    
    @Transactional
    public CodeFile saveCodeFile(CodeFile codeFile) {
        return codeFileRepository.save(codeFile);
    }
    
    @Transactional(readOnly = true)
    public Optional<CodeFile> findById(Long id) {
        return codeFileRepository.findById(id);
    }
    
    @Transactional(readOnly = true)
    public List<CodeFile> findByBranchId(Long branchId) {
        return codeFileRepository.findByBranchId(branchId);
    }
    
    @Transactional(readOnly = true)
    public List<CodeFile> findByLanguage(String language) {
        return codeFileRepository.findByLanguage(language);
    }
    
    @Transactional(readOnly = true)
    public List<CodeFile> findByOrganizationId(Long organizationId) {
        return codeFileRepository.findByOrganizationId(organizationId);
    }
    
    @Transactional
    public void deleteCodeFile(Long id) {
        codeFileRepository.deleteById(id);
    }
    
    @Transactional
    public void deleteByBranchId(Long branchId) {
        List<CodeFile> files = codeFileRepository.findByBranchId(branchId);
        codeFileRepository.deleteAll(files);
    }
    
    @Transactional(readOnly = true)
    public long countByBranchId(Long branchId) {
        return codeFileRepository.countByBranchId(branchId);
    }
    
    @Transactional(readOnly = true)
    public long countByLanguage(String language) {
        return codeFileRepository.countByLanguage(language);
    }
}
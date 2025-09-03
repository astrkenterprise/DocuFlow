package com.docuflow.repository;

import com.docuflow.model.CodeFile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CodeFileRepository extends JpaRepository<CodeFile, Long> {
    
    List<CodeFile> findByBranchId(Long branchId);
    
    List<CodeFile> findByLanguage(String language);
    
    Optional<CodeFile> findByBranchIdAndFilePath(Long branchId, String filePath);
    
    @Query("SELECT cf FROM CodeFile cf WHERE cf.branch.repository.organization.id = :organizationId")
    List<CodeFile> findByOrganizationId(@Param("organizationId") Long organizationId);
    
    @Query("SELECT cf FROM CodeFile cf LEFT JOIN FETCH cf.documentation WHERE cf.id = :id")
    Optional<CodeFile> findByIdWithDocumentation(@Param("id") Long id);
    
    long countByBranchId(Long branchId);
    
    long countByLanguage(String language);
    
    @Query("SELECT COUNT(cf) FROM CodeFile cf WHERE cf.branch.repository.id = :repositoryId")
    long countByRepositoryId(@Param("repositoryId") Long repositoryId);
}
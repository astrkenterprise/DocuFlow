package com.docuflow.repository;

import com.docuflow.model.Branch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BranchRepository extends JpaRepository<Branch, Long> {
    
    List<Branch> findByRepositoryId(Long repositoryId);
    
    Optional<Branch> findByRepositoryIdAndName(Long repositoryId, String name);
    
    @Query("SELECT b FROM Branch b LEFT JOIN FETCH b.codeFiles WHERE b.id = :id")
    Optional<Branch> findByIdWithCodeFiles(@Param("id") Long id);
    
    @Query("SELECT b FROM Branch b WHERE b.repository.organization.id = :organizationId")
    List<Branch> findByOrganizationId(@Param("organizationId") Long organizationId);
}
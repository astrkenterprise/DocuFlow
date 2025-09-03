package com.docuflow.repository;

import com.docuflow.model.Documentation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DocumentationRepository extends JpaRepository<Documentation, Long> {
    
    List<Documentation> findByStatus(Documentation.DocumentationStatus status);
    
    @Query("SELECT d FROM Documentation d WHERE d.codeFile.branch.repository.organization.id = :organizationId")
    List<Documentation> findByOrganizationId(@Param("organizationId") Long organizationId);
    
    // Text-based search methods temporarily disabled for H2 compatibility
    // List<Documentation> findByContentContainingIgnoreCase(String content);
}
package com.docuflow.repository;

import com.docuflow.model.Diagram;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DiagramRepository extends JpaRepository<Diagram, Long> {
    
    List<Diagram> findByRepositoryId(Long repositoryId);
    
    List<Diagram> findByBranchId(Long branchId);
    
    List<Diagram> findByType(Diagram.DiagramType type);
    
    List<Diagram> findByRepositoryIdAndType(Long repositoryId, Diagram.DiagramType type);
    
    Optional<Diagram> findByRepositoryIdAndTypeAndBranchIsNull(Long repositoryId, Diagram.DiagramType type);
    
    @Query("SELECT d FROM Diagram d WHERE d.repository.organization.id = :organizationId")
    List<Diagram> findByOrganizationId(@Param("organizationId") Long organizationId);
    
    @Query("SELECT d FROM Diagram d WHERE d.repository.organization.id = :organizationId AND d.type = :type")
    List<Diagram> findByOrganizationIdAndType(@Param("organizationId") Long organizationId, 
                                            @Param("type") Diagram.DiagramType type);
}
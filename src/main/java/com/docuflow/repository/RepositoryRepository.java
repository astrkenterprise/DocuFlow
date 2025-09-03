package com.docuflow.repository;

import com.docuflow.model.Repository;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

@org.springframework.stereotype.Repository
public interface RepositoryRepository extends JpaRepository<Repository, Long> {
    
    List<Repository> findByOrganizationId(Long organizationId);
    
    Optional<Repository> findByOrganizationIdAndName(Long organizationId, String name);
    
    List<Repository> findByStatus(Repository.RepositoryStatus status);
    
    @Query("SELECT r FROM Repository r LEFT JOIN FETCH r.branches WHERE r.id = :id")
    Optional<Repository> findByIdWithBranches(@Param("id") Long id);
    
    @Query("SELECT r FROM Repository r WHERE r.organization.id = :organizationId AND r.status = :status")
    List<Repository> findByOrganizationIdAndStatus(@Param("organizationId") Long organizationId, 
                                                  @Param("status") Repository.RepositoryStatus status);
}
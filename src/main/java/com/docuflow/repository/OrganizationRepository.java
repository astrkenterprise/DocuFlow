package com.docuflow.repository;

import com.docuflow.model.Organization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface OrganizationRepository extends JpaRepository<Organization, Long> {
    
    Optional<Organization> findByName(String name);
    
    boolean existsByName(String name);
    
    @Query("SELECT o FROM Organization o LEFT JOIN FETCH o.repositories WHERE o.id = :id")
    Optional<Organization> findByIdWithRepositories(Long id);
}
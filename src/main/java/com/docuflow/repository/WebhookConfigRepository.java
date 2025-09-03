package com.docuflow.repository;

import com.docuflow.model.WebhookConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WebhookConfigRepository extends JpaRepository<WebhookConfig, Long> {
    
    Optional<WebhookConfig> findByRepositoryId(Long repositoryId);
    
    List<WebhookConfig> findByIsActive(boolean isActive);
    
    List<WebhookConfig> findByRepositoryOrganizationId(Long organizationId);
    
    boolean existsByRepositoryId(Long repositoryId);
}
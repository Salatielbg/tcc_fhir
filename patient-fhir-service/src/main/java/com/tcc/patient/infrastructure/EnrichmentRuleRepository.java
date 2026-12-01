package com.tcc.patient.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EnrichmentRuleRepository extends JpaRepository<EnrichmentRuleEntity, Long> {
    List<EnrichmentRuleEntity> findByClientTenantIdAndActiveTrue(String clientTenantId);
}

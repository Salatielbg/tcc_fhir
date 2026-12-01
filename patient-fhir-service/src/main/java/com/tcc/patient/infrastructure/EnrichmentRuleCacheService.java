package com.tcc.patient.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class EnrichmentRuleCacheService {

    private static final Logger log = LoggerFactory.getLogger(EnrichmentRuleCacheService.class);
    private final EnrichmentRuleRepository repository;

    public EnrichmentRuleCacheService(EnrichmentRuleRepository repository) {
        this.repository = repository;
    }

    @Cacheable(value = "enrichmentRules", key = "#clientTenantId")
    public List<EnrichmentRuleEntity> getActiveRules(String clientTenantId) {
        log.info("[CACHE MISS] Consultando regras ativas no banco de dados para o tenant '{}'", clientTenantId);
        return repository.findByClientTenantIdAndActiveTrue(clientTenantId);
    }

    @CacheEvict(value = "enrichmentRules", key = "#clientTenantId")
    public void evictRulesCache(String clientTenantId) {
        log.info("[CACHE EVICT] Invalidação explícita de cache de regras executada para o tenant '{}'", clientTenantId);
    }
}

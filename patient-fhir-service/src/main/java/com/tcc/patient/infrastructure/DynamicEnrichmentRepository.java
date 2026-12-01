package com.tcc.patient.infrastructure;

import com.jayway.jsonpath.JsonPath;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class DynamicEnrichmentRepository {

    private static final Logger log = LoggerFactory.getLogger(DynamicEnrichmentRepository.class);
    private final JdbcTemplate jdbcTemplate;
    private final EnrichmentRuleCacheService cacheService;

    private final com.github.benmanes.caffeine.cache.Cache<String, Map<String, Object>> satelliteDataCache =
            com.github.benmanes.caffeine.cache.Caffeine.newBuilder()
                    .maximumSize(10_000)
                    .expireAfterWrite(java.time.Duration.ofMinutes(10))
                    .build();

    public DynamicEnrichmentRepository(JdbcTemplate jdbcTemplate, EnrichmentRuleCacheService cacheService) {
        this.jdbcTemplate = jdbcTemplate;
        this.cacheService = cacheService;
    }

    public void clearSatelliteCache() {
        satelliteDataCache.invalidateAll();
    }

    public Map<String, Object> enrichUserData(String rawJson, String clientTenantId) {
        Map<String, Object> enrichedPayload = new HashMap<>();
        
        String op = null;
        try {
            String opPath = rawJson.contains("\"payload\":") ? "$.payload.op" : "$.op";
            op = JsonPath.read(rawJson, opPath);
        } catch (Exception ignored) {
        }

        boolean isDelete = "d".equalsIgnoreCase(op);
        String dataField = isDelete ? "before" : "after";
        String prefix = rawJson.contains("\"payload\":") ? "$.payload." + dataField : "$." + dataField;

        try {
            Map<String, Object> basePayload = JsonPath.read(rawJson, prefix);
            Map<String, Object> upper = uppercaseKeys(basePayload);
            
            if (isDelete) {
                // Ao capturar evento de exclusão física (op = 'd'), convertemos em cancelamento lógico
                upper.put("ST_BENEFICIARIO", "C");
                upper.put("CSITUUSUA", "C");
                if (!upper.containsKey("DT_CANCELAMENTO") || upper.get("DT_CANCELAMENTO") == null) {
                    long nowMillis = System.currentTimeMillis();
                    upper.put("DT_CANCELAMENTO", nowMillis);
                }
            }

            enrichedPayload.put("tb_beneficiario", upper);
        } catch (Exception e) {
            log.warn("Payload base {} não é um Map ou não foi encontrado: {}", prefix, e.getMessage());
        }

        // Obtem regras do Cache
        List<EnrichmentRuleEntity> rules = cacheService.getActiveRules(clientTenantId);

        for (EnrichmentRuleEntity rule : rules) {
            try {
                // Dinamicamente extrai a chave estrangeira do JSON
                String resolvedPath = rule.getSourceKeyPath()
                        .replace("$.payload.after", prefix)
                        .replace("$.after", prefix);
                Object foreignKey = JsonPath.read(rawJson, resolvedPath);
                
                if (foreignKey != null) {
                    String cacheKey = clientTenantId + ":" + rule.getTargetNode() + ":" + foreignKey;
                    Map<String, Object> upperResult = satelliteDataCache.get(cacheKey, k -> {
                        Map<String, Object> result = jdbcTemplate.queryForMap(rule.getSqlQuery(), foreignKey);
                        return uppercaseKeys(result);
                    });
                    
                    if (upperResult != null) {
                        enrichedPayload.put(rule.getTargetNode(), upperResult);
                    }
                }
            } catch (Exception e) {
                log.warn("Erro ao aplicar regra de enriquecimento para o nó {}: {}", rule.getTargetNode(), e.getMessage());
            }
        }

        enrichPlano(enrichedPayload);

        return enrichedPayload;
    }

    public Map<String, Object> enrichBeneficiaryById(Long cdBeneficiario, String clientTenantId) {
        Map<String, Object> enrichedPayload = new HashMap<>();
        try {
            Map<String, Object> basePayload = jdbcTemplate.queryForMap(
                    "SELECT * FROM OPERADORA.TB_BENEFICIARIO WHERE CD_BENEFICIARIO = ?", cdBeneficiario);
            Map<String, Object> upper = uppercaseKeys(basePayload);
            enrichedPayload.put("tb_beneficiario", upper);

            List<EnrichmentRuleEntity> rules = cacheService.getActiveRules(clientTenantId);
            for (EnrichmentRuleEntity rule : rules) {
                try {
                    // Extrai nome da coluna a partir do JsonPath (ex: $.payload.after.cd_pessoa -> CD_PESSOA)
                    String path = rule.getSourceKeyPath();
                    String col = path.substring(path.lastIndexOf('.') + 1).toUpperCase();
                    Object foreignKey = upper.get(col);

                    if (foreignKey != null) {
                        final Object finalFk = foreignKey;
                        String cacheKey = clientTenantId + ":" + rule.getTargetNode() + ":" + foreignKey;
                        Map<String, Object> upperResult = satelliteDataCache.get(cacheKey, k -> {
                            Map<String, Object> result = jdbcTemplate.queryForMap(rule.getSqlQuery(), finalFk);
                            return uppercaseKeys(result);
                        });
                        
                        if (upperResult != null) {
                            enrichedPayload.put(rule.getTargetNode(), upperResult);
                        }
                    }
                } catch (Exception ex) {
                    log.warn("Erro ao aplicar regra sob demanda para nó {}: {}", rule.getTargetNode(), ex.getMessage());
                }
            }

            enrichPlano(enrichedPayload);
        } catch (Exception e) {
            log.error("Beneficiário não encontrado para ID {}: {}", cdBeneficiario, e.getMessage());
            return null;
        }
        return enrichedPayload;
    }

    private void enrichPlano(Map<String, Object> enrichedPayload) {
        try {
            Map<String, Object> titular = (Map<String, Object>) enrichedPayload.get("tb_titular");
            if (titular != null) {
                Object cPlano = titular.get("CD_PLANO");
                if (cPlano != null) {
                    String cacheKey = "tb_plano:" + cPlano;
                    Map<String, Object> upperPlano = satelliteDataCache.get(cacheKey, k -> {
                        Map<String, Object> plano = jdbcTemplate.queryForMap("SELECT * FROM OPERADORA.TB_PLANO WHERE CD_PLANO = ?", cPlano);
                        return uppercaseKeys(plano);
                    });
                    
                    if (upperPlano != null) {
                        enrichedPayload.put("tb_plano", upperPlano);
                    }
                }
            }
        } catch (Exception e) {
            log.debug("Plano não localizado ou erro na consulta de plano: {}", e.getMessage());
        }
    }
    
    private Map<String, Object> uppercaseKeys(Map<String, Object> map) {
        Map<String, Object> upperMap = new HashMap<>();
        if (map != null) {
            map.forEach((k, v) -> {
                String upperKey = k.toUpperCase();
                upperMap.put(upperKey, v);
                
                // Mapeamento bidirecional entre colunas padronizadas TB_* e compatibilidade
                if ("CD_BENEFICIARIO".equals(upperKey)) upperMap.put("CUSUARIO", v);
                if ("CUSUARIO".equals(upperKey)) upperMap.put("CD_BENEFICIARIO", v);
                if ("CD_PESSOA".equals(upperKey)) upperMap.put("CPESSOA", v);
                if ("CPESSOA".equals(upperKey)) upperMap.put("CD_PESSOA", v);
                if ("NR_CARTEIRA".equals(upperKey)) upperMap.put("NMATRUSUA", v);
                if ("NMATRUSUA".equals(upperKey)) upperMap.put("NR_CARTEIRA", v);
                if ("ST_BENEFICIARIO".equals(upperKey)) upperMap.put("CSITUUSUA", v);
                if ("CSITUUSUA".equals(upperKey)) upperMap.put("ST_BENEFICIARIO", v);
                if ("DT_CANCELAMENTO".equals(upperKey)) upperMap.put("DSITUUSUA", v);
                if ("DSITUUSUA".equals(upperKey)) upperMap.put("DT_CANCELAMENTO", v);
                if ("CD_TITULO".equals(upperKey)) upperMap.put("CTITULO", v);
                if ("CTITULO".equals(upperKey)) upperMap.put("CD_TITULO", v);
                if ("CD_GRAU_PARENTESCO".equals(upperKey)) upperMap.put("CGRAUUSUA", v);
                if ("CGRAUUSUA".equals(upperKey)) upperMap.put("CD_GRAU_PARENTESCO", v);
                if ("DT_INCLUSAO".equals(upperKey)) upperMap.put("DINCLUSUA", v);
                if ("DINCLUSUA".equals(upperKey)) upperMap.put("DT_INCLUSAO", v);
                if ("DT_VALIDADE".equals(upperKey)) upperMap.put("DPVALUSUA", v);
                if ("DPVALUSUA".equals(upperKey)) upperMap.put("DT_VALIDADE", v);
            });
        }
        return upperMap;
    }
}

package com.tcc.patient.infrastructure;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DynamicEnrichmentRepositoryTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private EnrichmentRuleCacheService cacheService;

    private DynamicEnrichmentRepository repository;

    @BeforeEach
    void setUp() {
        repository = new DynamicEnrichmentRepository(jdbcTemplate, cacheService);
    }

    @Test
    @DisplayName("Deve enriquecer payload normal a partir de $.payload.after para mutações de inserção/atualização")
    void shouldEnrichUserDataForInsertOrUpdate() {
        String rawJson = """
        {
          "payload": {
            "op": "c",
            "after": {
              "cd_beneficiario": 100,
              "cd_pessoa": 200,
              "st_beneficiario": "A"
            }
          }
        }
        """;

        when(cacheService.getActiveRules("tenant-1")).thenReturn(Collections.emptyList());

        Map<String, Object> result = repository.enrichUserData(rawJson, "tenant-1");

        assertNotNull(result);
        assertTrue(result.containsKey("tb_beneficiario"));
        @SuppressWarnings("unchecked")
        Map<String, Object> beneficiario = (Map<String, Object>) result.get("tb_beneficiario");
        assertEquals(100, beneficiario.get("CD_BENEFICIARIO"));
        assertEquals("A", beneficiario.get("ST_BENEFICIARIO"));
    }

    @Test
    @DisplayName("Deve extrair dados de $.payload.before e definir soft-delete quando op = 'd'")
    void shouldEnrichUserDataForDeleteOperation() {
        String rawDeleteJson = """
        {
          "payload": {
            "op": "d",
            "before": {
              "cd_beneficiario": 300,
              "cd_pessoa": 400,
              "st_beneficiario": "A"
            },
            "after": null
          }
        }
        """;

        when(cacheService.getActiveRules("tenant-1")).thenReturn(Collections.emptyList());

        Map<String, Object> result = repository.enrichUserData(rawDeleteJson, "tenant-1");

        assertNotNull(result);
        assertTrue(result.containsKey("tb_beneficiario"));
        @SuppressWarnings("unchecked")
        Map<String, Object> beneficiario = (Map<String, Object>) result.get("tb_beneficiario");
        assertEquals(300, beneficiario.get("CD_BENEFICIARIO"));
        assertEquals("C", beneficiario.get("ST_BENEFICIARIO"));
        assertNotNull(beneficiario.get("DT_CANCELAMENTO"));
    }

    @Test
    @DisplayName("Deve utilizar cache Caffeine para dados satélites evitando múltiplas queries SQL ao banco")
    void shouldCacheSatelliteDataToAvoidRepeatedSqlQueries() {
        String payload1 = """
        {
          "payload": {
            "op": "c",
            "after": { "cd_beneficiario": 500, "cd_pessoa": 200 }
          }
        }
        """;
        String payload2 = """
        {
          "payload": {
            "op": "u",
            "after": { "cd_beneficiario": 501, "cd_pessoa": 200 }
          }
        }
        """;

        EnrichmentRuleEntity rule = new EnrichmentRuleEntity();
        rule.setClientTenantId("tenant-cache");
        rule.setTargetNode("tb_pessoa");
        rule.setSourceKeyPath("$.payload.after.cd_pessoa");
        rule.setSqlQuery("SELECT * FROM OPERADORA.TB_PESSOA WHERE CD_PESSOA = ?");
        rule.setActive(true);

        when(cacheService.getActiveRules("tenant-cache")).thenReturn(java.util.List.of(rule));
        when(jdbcTemplate.queryForMap(rule.getSqlQuery(), 200))
                .thenReturn(Map.of("CD_PESSOA", 200, "NM_PESSOA", "Carlos Silva"));

        repository.clearSatelliteCache();

        // 1ª execução -> Consulta no jdbcTemplate
        Map<String, Object> res1 = repository.enrichUserData(payload1, "tenant-cache");
        assertNotNull(res1.get("tb_pessoa"));

        // 2ª execução com mesma chave -> Deve vir do cache
        Map<String, Object> res2 = repository.enrichUserData(payload2, "tenant-cache");
        assertNotNull(res2.get("tb_pessoa"));

        verify(jdbcTemplate, times(1)).queryForMap(rule.getSqlQuery(), 200);
    }
}

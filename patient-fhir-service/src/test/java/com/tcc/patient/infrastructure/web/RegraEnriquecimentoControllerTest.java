package com.tcc.patient.infrastructure.web;

import com.tcc.patient.infrastructure.EnrichmentRuleCacheService;
import com.tcc.patient.infrastructure.EnrichmentRuleEntity;
import com.tcc.patient.infrastructure.EnrichmentRuleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class RegraEnriquecimentoControllerTest {

    private MockMvc mockMvc;

    @Mock
    private EnrichmentRuleCacheService cacheService;

    @Mock
    private EnrichmentRuleRepository repository;

    @BeforeEach
    void setUp() {
        RegraEnriquecimentoController controller = new RegraEnriquecimentoController(cacheService, repository);
        this.mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("Deve listar regras ativas do tenant com sucesso")
    void deveListarRegrasAtivas() throws Exception {
        EnrichmentRuleEntity regra = new EnrichmentRuleEntity();
        regra.setId(1L);
        regra.setClientTenantId("clinica-123");
        regra.setTargetNode("tb_pessoa");
        regra.setSourceKeyPath("$.payload.after.cd_pessoa");
        regra.setSqlQuery("SELECT * FROM OPERADORA.TB_PESSOA WHERE CD_PESSOA = ?");
        regra.setActive(true);

        when(cacheService.getActiveRules("clinica-123")).thenReturn(List.of(regra));

        mockMvc.perform(get("/api/v1/regras/clinica-123")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].targetNode").value("tb_pessoa"))
                .andExpect(jsonPath("$[0].clientTenantId").value("clinica-123"));

        verify(cacheService, times(1)).getActiveRules("clinica-123");
    }

    @Test
    @DisplayName("Deve invalidar cache de regras do tenant sob demanda com sucesso")
    void deveInvalidarCacheComSucesso() throws Exception {
        doNothing().when(cacheService).evictRulesCache("clinica-123");

        mockMvc.perform(post("/api/v1/regras/cache/invalidar/clinica-123")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCESSO"))
                .andExpect(jsonPath("$.tenantId").value("clinica-123"));

        verify(cacheService, times(1)).evictRulesCache("clinica-123");
    }

    @Test
    @DisplayName("Deve salvar nova regra e disparar invalidação de cache")
    void deveSalvarRegraEInvalidarCache() throws Exception {
        EnrichmentRuleEntity regraSalva = new EnrichmentRuleEntity();
        regraSalva.setId(2L);
        regraSalva.setClientTenantId("clinica-123");
        regraSalva.setTargetNode("tb_titular");
        regraSalva.setSourceKeyPath("$.payload.after.cd_titulo");
        regraSalva.setSqlQuery("SELECT * FROM OPERADORA.TB_TITULAR WHERE CD_TITULO = ?");
        regraSalva.setActive(true);

        when(repository.save(any(EnrichmentRuleEntity.class))).thenReturn(regraSalva);
        doNothing().when(cacheService).evictRulesCache("clinica-123");

        String payloadJson = """
                {
                    "clientTenantId": "clinica-123",
                    "targetNode": "tb_titular",
                    "sourceKeyPath": "$.payload.after.cd_titulo",
                    "sqlQuery": "SELECT * FROM OPERADORA.TB_TITULAR WHERE CD_TITULO = ?",
                    "active": true
                }
                """;

        mockMvc.perform(post("/api/v1/regras")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payloadJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(2L))
                .andExpect(jsonPath("$.targetNode").value("tb_titular"));

        verify(repository, times(1)).save(any(EnrichmentRuleEntity.class));
        verify(cacheService, times(1)).evictRulesCache("clinica-123");
    }
}

package com.tcc.patient.infrastructure.web;

import com.tcc.patient.infrastructure.EnrichmentRuleCacheService;
import com.tcc.patient.infrastructure.EnrichmentRuleEntity;
import com.tcc.patient.infrastructure.EnrichmentRuleRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/regras")
@Tag(name = "Regras de Enriquecimento (Control Plane)", description = "APIs para gestão dinâmica de regras em banco e invalidação de cache Caffeine sem interrupção de serviço")
public class RegraEnriquecimentoController {

    private static final Logger log = LoggerFactory.getLogger(RegraEnriquecimentoController.class);

    private final EnrichmentRuleCacheService cacheService;
    private final EnrichmentRuleRepository repository;

    public RegraEnriquecimentoController(EnrichmentRuleCacheService cacheService, EnrichmentRuleRepository repository) {
        this.cacheService = cacheService;
        this.repository = repository;
    }

    @GetMapping("/{tenantId}")
    @Operation(summary = "Listar regras ativas por Tenant", description = "Recupera todas as regras de enriquecimento ativas cadastradas na tabela middleware.tb_enrichment_rules para a clínica/tenant especificado.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Regras recuperadas com sucesso")
    })
    public ResponseEntity<List<EnrichmentRuleEntity>> listarRegrasAtivas(
            @Parameter(description = "Identificador único da clínica ou tenant (ex: clinica-123)", example = "clinica-123")
            @PathVariable String tenantId) {
        log.info("Requisição GET recebida para listar regras ativas do tenant: '{}'", tenantId);
        List<EnrichmentRuleEntity> regras = cacheService.getActiveRules(tenantId);
        return ResponseEntity.ok(regras);
    }

    @PostMapping("/cache/invalidar/{tenantId}")
    @Operation(summary = "Invalidar cache de regras do Tenant", description = "Purga explicitamente do cache Caffeine em memória as regras do tenant, forçando a leitura imediata das mutações feitas no banco de dados.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Cache invalidado com sucesso")
    })
    public ResponseEntity<Map<String, Object>> invalidarCache(
            @Parameter(description = "Identificador único da clínica ou tenant (ex: clinica-123)", example = "clinica-123")
            @PathVariable String tenantId) {
        log.info("Requisição POST recebida para invalidar cache do tenant: '{}'", tenantId);
        cacheService.evictRulesCache(tenantId);

        Map<String, Object> resposta = new LinkedHashMap<>();
        resposta.put("status", "SUCESSO");
        resposta.put("mensagem", "Cache de regras de enriquecimento invalidado com sucesso para o tenant informado.");
        resposta.put("tenantId", tenantId);
        resposta.put("timestamp", Instant.now().toString());

        return ResponseEntity.ok(resposta);
    }

    @PostMapping
    @Operation(summary = "Cadastrar ou atualizar regra de enriquecimento", description = "Salva uma nova regra de subquery de enriquecimento no banco e automaticamente purga o cache Caffeine do tenant correspondente.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Regra cadastrada com sucesso e cache invalidado")
    })
    public ResponseEntity<EnrichmentRuleEntity> criarOuAtualizarRegra(
            @RequestBody EnrichmentRuleEntity regra) {
        log.info("Requisição POST recebida para cadastrar/atualizar regra para nó alvo '{}' do tenant '{}'", 
                regra.getTargetNode(), regra.getClientTenantId());
        
        EnrichmentRuleEntity salva = repository.save(regra);
        // Invalida o cache para que a nova regra entre em vigor imediatamente
        cacheService.evictRulesCache(salva.getClientTenantId());
        
        return ResponseEntity.status(HttpStatus.CREATED).body(salva);
    }
}

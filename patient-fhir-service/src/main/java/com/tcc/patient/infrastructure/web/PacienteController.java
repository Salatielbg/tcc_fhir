package com.tcc.patient.infrastructure.web;

import ca.uhn.fhir.context.FhirContext;
import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import com.tcc.patient.domain.FhirResourceBuilder;
import com.tcc.patient.infrastructure.DynamicEnrichmentRepository;
import com.tcc.patient.infrastructure.FhirMappingProperties;
import org.hl7.fhir.r4.model.Bundle;
import org.hl7.fhir.r4.model.Coverage;
import org.hl7.fhir.r4.model.Patient;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/pacientes")
@Tag(name = "Pacientes e Recursos FHIR R4", description = "Consultas e geração sob demanda de recursos canônicos HL7 FHIR R4 (Bundle, Patient, Coverage) e prévias comparativas a partir do modelo legado")
public class PacienteController {

    private static final Logger log = LoggerFactory.getLogger(PacienteController.class);

    private final DynamicEnrichmentRepository enrichmentRepository;
    private final FhirMappingProperties mappingProperties;
    private final FhirResourceBuilder fhirResourceBuilder;
    private final FhirContext fhirContext;

    @Autowired
    public PacienteController(DynamicEnrichmentRepository enrichmentRepository,
                              FhirMappingProperties mappingProperties,
                              FhirResourceBuilder fhirResourceBuilder,
                              FhirContext fhirContext) {
        this.enrichmentRepository = enrichmentRepository;
        this.mappingProperties = mappingProperties;
        this.fhirResourceBuilder = fhirResourceBuilder;
        this.fhirContext = fhirContext;
    }

    public PacienteController(DynamicEnrichmentRepository enrichmentRepository,
                              FhirMappingProperties mappingProperties,
                              FhirResourceBuilder fhirResourceBuilder) {
        this(enrichmentRepository, mappingProperties, fhirResourceBuilder, FhirContext.forR4());
    }

    @GetMapping(value = "/{id}/fhir", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Gerar e obter Bundle FHIR R4 por ID", description = "Recupera os dados transacionais do beneficiário no banco legado, executa o enriquecimento dinâmico via regras cadastradas e compõe um Bundle FHIR R4 contendo os recursos Patient e Coverage padronizados.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Bundle FHIR R4 gerado com sucesso"),
            @ApiResponse(responseCode = "404", description = "Beneficiário não encontrado para o ID informado")
    })
    public ResponseEntity<String> obterRecursoFhirPorId(
            @Parameter(description = "Identificador (ID/Código) do beneficiário na base legada", example = "10001")
            @PathVariable Long id,
            @Parameter(description = "Identificador do Tenant/Clínica para aplicação das regras de enriquecimento", example = "clinica-123")
            @RequestParam(defaultValue = "clinica-123") String tenantId) {
        
        log.info("Requisição GET recebida para obter Bundle FHIR do beneficiário ID {} (tenant: '{}')", id, tenantId);

        Map<String, Object> enrichedPayload = enrichmentRepository.enrichBeneficiaryById(id, tenantId);
        if (enrichedPayload == null || enrichedPayload.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        DocumentContext context = JsonPath.parse(enrichedPayload);
        Patient patient = fhirResourceBuilder.buildPatient(context, mappingProperties.getPatient());
        Coverage coverage = fhirResourceBuilder.buildCoverage(context, mappingProperties.getCoverage());

        Bundle bundle = new Bundle();
        bundle.setType(Bundle.BundleType.MESSAGE);
        bundle.setId("Bundle-" + patient.getIdElement().getIdPart());
        bundle.addEntry().setResource(patient).setFullUrl("Patient/" + patient.getIdElement().getIdPart());
        bundle.addEntry().setResource(coverage).setFullUrl("Coverage/" + coverage.getIdElement().getIdPart());

        String fhirJson = fhirContext.newJsonParser().setPrettyPrint(true).encodeResourceToString(bundle);
        return ResponseEntity.ok(fhirJson);
    }

    @GetMapping(value = "/{id}/previa", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Obter prévia comparativa (Relacional vs FHIR R4)", description = "Retorna um comparativo contendo o payload relacional enriquecido e o recurso canônico HL7 FHIR R4 correspondente, ideal para auditoria, validações de arquitetura e testes do TCC.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Comparativo gerado com sucesso"),
            @ApiResponse(responseCode = "404", description = "Beneficiário não encontrado para o ID informado")
    })
    public ResponseEntity<Map<String, Object>> obterPreviaComparativa(
            @Parameter(description = "Identificador (ID/Código) do beneficiário na base legada", example = "10001")
            @PathVariable Long id,
            @Parameter(description = "Identificador do Tenant/Clínica para aplicação das regras de enriquecimento", example = "clinica-123")
            @RequestParam(defaultValue = "clinica-123") String tenantId) {
        
        log.info("Requisição GET recebida para prévia comparativa do beneficiário ID {} (tenant: '{}')", id, tenantId);

        Map<String, Object> enrichedPayload = enrichmentRepository.enrichBeneficiaryById(id, tenantId);
        if (enrichedPayload == null || enrichedPayload.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        DocumentContext context = JsonPath.parse(enrichedPayload);
        Patient patient = fhirResourceBuilder.buildPatient(context, mappingProperties.getPatient());
        Coverage coverage = fhirResourceBuilder.buildCoverage(context, mappingProperties.getCoverage());

        Bundle bundle = new Bundle();
        bundle.setType(Bundle.BundleType.MESSAGE);
        bundle.setId("Bundle-" + patient.getIdElement().getIdPart());
        bundle.addEntry().setResource(patient).setFullUrl("Patient/" + patient.getIdElement().getIdPart());
        bundle.addEntry().setResource(coverage).setFullUrl("Coverage/" + coverage.getIdElement().getIdPart());

        String fhirJson = fhirContext.newJsonParser().setPrettyPrint(true).encodeResourceToString(bundle);

        Map<String, Object> resposta = new LinkedHashMap<>();
        resposta.put("cdBeneficiario", id);
        resposta.put("tenantId", tenantId);
        resposta.put("dadosRelacionaisEnriquecidos", enrichedPayload);
        resposta.put("recursoFhirR4RawJson", fhirJson);

        return ResponseEntity.ok(resposta);
    }
}

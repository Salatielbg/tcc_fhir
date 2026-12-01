package com.tcc.patient.infrastructure.web;

import com.tcc.patient.domain.FhirResourceBuilder;
import com.tcc.patient.infrastructure.DynamicEnrichmentRepository;
import com.tcc.patient.infrastructure.FhirMappingProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.HashMap;
import java.util.Map;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class PacienteControllerTest {

    private MockMvc mockMvc;

    @Mock
    private DynamicEnrichmentRepository enrichmentRepository;

    private FhirMappingProperties mappingProperties;
    private FhirResourceBuilder fhirResourceBuilder;

    @BeforeEach
    void setUp() {
        mappingProperties = new FhirMappingProperties();
        
        Map<String, String> patientMap = new HashMap<>();
        patientMap.put("id", "$.tb_beneficiario.CD_BENEFICIARIO");
        patientMap.put("pessoa", "$.tb_beneficiario.CD_PESSOA");
        patientMap.put("carteira", "$.tb_beneficiario.NR_CARTEIRA");
        patientMap.put("status", "$.tb_beneficiario.ST_BENEFICIARIO");
        mappingProperties.setPatient(patientMap);

        Map<String, String> coverageMap = new HashMap<>();
        coverageMap.put("id", "$.tb_beneficiario.CD_BENEFICIARIO");
        coverageMap.put("status", "$.tb_beneficiario.ST_BENEFICIARIO");
        coverageMap.put("statusDate", "$.tb_beneficiario.DT_CANCELAMENTO");
        coverageMap.put("subscriberId", "$.tb_titular.CD_TITULO");
        coverageMap.put("beneficiaryId", "$.tb_beneficiario.CD_BENEFICIARIO");
        coverageMap.put("dependent", "$.tb_beneficiario.CD_GRAU_PARENTESCO");
        coverageMap.put("periodStart", "$.tb_beneficiario.DT_INCLUSAO");
        coverageMap.put("periodEnd", "$.tb_beneficiario.DT_VALIDADE");
        coverageMap.put("titular", "$.tb_beneficiario.CD_TITULO");
        mappingProperties.setCoverage(coverageMap);

        fhirResourceBuilder = new FhirResourceBuilder();

        PacienteController controller = new PacienteController(enrichmentRepository, mappingProperties, fhirResourceBuilder);
        this.mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("Deve retornar 404 quando o beneficiário não for encontrado")
    void deveRetornar404QuandoNaoEncontrado() throws Exception {
        when(enrichmentRepository.enrichBeneficiaryById(eq(999L), eq("clinica-123"))).thenReturn(null);

        mockMvc.perform(get("/api/v1/pacientes/999/fhir")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Deve gerar Bundle HL7 FHIR R4 sob demanda com sucesso")
    void deveGerarBundleFhirComSucesso() throws Exception {
        Map<String, Object> enriched = new HashMap<>();
        Map<String, Object> beneficiario = new HashMap<>();
        beneficiario.put("CD_BENEFICIARIO", "1001");
        beneficiario.put("CD_PESSOA", "2001");
        beneficiario.put("NR_CARTEIRA", "CART-998877");
        beneficiario.put("ST_BENEFICIARIO", "A");
        beneficiario.put("CD_TITULO", "501");
        beneficiario.put("CD_GRAU_PARENTESCO", "0");
        beneficiario.put("DT_INCLUSAO", "2024-01-01");
        beneficiario.put("DT_VALIDADE", "2026-12-31");
        enriched.put("tb_beneficiario", beneficiario);

        Map<String, Object> titular = new HashMap<>();
        titular.put("CD_TITULO", "501");
        enriched.put("tb_titular", titular);

        when(enrichmentRepository.enrichBeneficiaryById(eq(1001L), eq("clinica-123"))).thenReturn(enriched);

        mockMvc.perform(get("/api/v1/pacientes/1001/fhir")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resourceType").value("Bundle"))
                .andExpect(jsonPath("$.type").value("message"))
                .andExpect(jsonPath("$.entry[0].resource.resourceType").value("Patient"))
                .andExpect(jsonPath("$.entry[1].resource.resourceType").value("Coverage"));
    }

    @Test
    @DisplayName("Deve retornar prévia comparativa entre relacional e FHIR")
    void deveRetornarPreviaComparativa() throws Exception {
        Map<String, Object> enriched = new HashMap<>();
        Map<String, Object> beneficiario = new HashMap<>();
        beneficiario.put("CD_BENEFICIARIO", "1002");
        beneficiario.put("CD_PESSOA", "2002");
        beneficiario.put("NR_CARTEIRA", "CART-12345");
        beneficiario.put("ST_BENEFICIARIO", "A");
        beneficiario.put("CD_TITULO", "502");
        beneficiario.put("CD_GRAU_PARENTESCO", "1");
        enriched.put("tb_beneficiario", beneficiario);

        Map<String, Object> titular = new HashMap<>();
        titular.put("CD_TITULO", "502");
        enriched.put("tb_titular", titular);

        when(enrichmentRepository.enrichBeneficiaryById(eq(1002L), eq("clinica-123"))).thenReturn(enriched);

        mockMvc.perform(get("/api/v1/pacientes/1002/previa")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cdBeneficiario").value(1002))
                .andExpect(jsonPath("$.tenantId").value("clinica-123"))
                .andExpect(jsonPath("$.dadosRelacionaisEnriquecidos").exists())
                .andExpect(jsonPath("$.recursoFhirR4RawJson").exists());
    }
}

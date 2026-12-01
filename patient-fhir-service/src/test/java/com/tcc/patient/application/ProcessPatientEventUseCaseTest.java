package com.tcc.patient.application;

import ca.uhn.fhir.context.FhirContext;
import com.tcc.patient.domain.FhirResourceBuilder;
import com.tcc.patient.infrastructure.DynamicEnrichmentRepository;
import com.tcc.patient.infrastructure.FhirMappingProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProcessPatientEventUseCaseTest {

    @Mock
    private DynamicEnrichmentRepository enrichmentRepository;

    @Mock
    private RabbitTemplate rabbitTemplate;

    private FhirMappingProperties mappingProperties;
    private FhirResourceBuilder fhirResourceBuilder;
    private FhirContext fhirContext;
    private TenantResolver tenantResolver;
    private ProcessPatientEventUseCase useCase;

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
        coverageMap.put("subscriberId", "$.tb_titular.CD_TITULO");
        coverageMap.put("beneficiaryId", "$.tb_beneficiario.CD_BENEFICIARIO");
        mappingProperties.setCoverage(coverageMap);

        fhirResourceBuilder = new FhirResourceBuilder();
        fhirContext = FhirContext.forR4();
        tenantResolver = new TenantResolver("clinica-default");

        useCase = new ProcessPatientEventUseCase(
                enrichmentRepository,
                mappingProperties,
                fhirResourceBuilder,
                rabbitTemplate,
                fhirContext,
                tenantResolver
        );
    }

    @Test
    @DisplayName("Deve processar evento com tenant extraído dinamicamente de headers AMQP")
    void shouldProcessEventWithTenantFromAmqpHeaders() {
        String cdcPayload = """
        {
          "payload": {
            "op": "c",
            "source": {
              "table": "tb_beneficiario"
            },
            "after": {
              "cd_beneficiario": 1001,
              "cd_pessoa": 2001,
              "nr_carteira": "CART-1001",
              "st_beneficiario": "A"
            }
          }
        }
        """;

        Map<String, Object> headers = new HashMap<>();
        headers.put("tenant_id", "clinica-sp");

        Map<String, Object> enriched = new HashMap<>();
        Map<String, Object> beneficiario = new HashMap<>();
        beneficiario.put("CD_BENEFICIARIO", "1001");
        beneficiario.put("CD_PESSOA", "2001");
        beneficiario.put("NR_CARTEIRA", "CART-1001");
        beneficiario.put("ST_BENEFICIARIO", "A");
        enriched.put("tb_beneficiario", beneficiario);

        when(enrichmentRepository.enrichUserData(cdcPayload, "clinica-sp")).thenReturn(enriched);

        useCase.execute(cdcPayload, headers);

        verify(enrichmentRepository, times(1)).enrichUserData(cdcPayload, "clinica-sp");

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(rabbitTemplate, times(1)).convertAndSend(eq("fhir.protocolo.gerado"), captor.capture());

        String bundleJson = captor.getValue();
        assertNotNull(bundleJson);
        assertTrue(bundleJson.contains("\"resourceType\":\"Bundle\"") || bundleJson.contains("\"resourceType\": \"Bundle\""));
        assertTrue(bundleJson.contains("\"resourceType\":\"Patient\"") || bundleJson.contains("\"resourceType\": \"Patient\""));
        assertTrue(bundleJson.contains("\"resourceType\":\"Coverage\"") || bundleJson.contains("\"resourceType\": \"Coverage\""));
    }

    @Test
    @DisplayName("Deve processar mutação de exclusão CDC (op = 'd') gerando Bundle com Coverage CANCELLED")
    void shouldProcessDeleteEventAsCancelledCoverage() {
        String cdcDeletePayload = """
        {
          "payload": {
            "op": "d",
            "source": {
              "table": "tb_beneficiario"
            },
            "before": {
              "cd_beneficiario": 5005,
              "cd_pessoa": 6006,
              "nr_carteira": "CART-5005",
              "st_beneficiario": "A"
            },
            "after": null
          }
        }
        """;

        Map<String, Object> enriched = new HashMap<>();
        Map<String, Object> beneficiario = new HashMap<>();
        beneficiario.put("CD_BENEFICIARIO", "5005");
        beneficiario.put("CD_PESSOA", "6006");
        beneficiario.put("NR_CARTEIRA", "CART-5005");
        beneficiario.put("ST_BENEFICIARIO", "C"); // Convertido para Cancelado
        beneficiario.put("DT_CANCELAMENTO", 1600000000000L); // Data passada
        enriched.put("tb_beneficiario", beneficiario);

        when(enrichmentRepository.enrichUserData(cdcDeletePayload, "clinica-default")).thenReturn(enriched);

        useCase.execute(cdcDeletePayload);

        verify(enrichmentRepository, times(1)).enrichUserData(cdcDeletePayload, "clinica-default");

        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(rabbitTemplate, times(1)).convertAndSend(eq("fhir.protocolo.gerado"), captor.capture());

        String bundleJson = captor.getValue();
        org.hl7.fhir.r4.model.Bundle bundle = fhirContext.newJsonParser().parseResource(org.hl7.fhir.r4.model.Bundle.class, bundleJson);
        assertNotNull(bundle);

        org.hl7.fhir.r4.model.Coverage coverage = bundle.getEntry().stream()
                .map(org.hl7.fhir.r4.model.Bundle.BundleEntryComponent::getResource)
                .filter(org.hl7.fhir.r4.model.Coverage.class::isInstance)
                .map(org.hl7.fhir.r4.model.Coverage.class::cast)
                .findFirst()
                .orElse(null);

        assertNotNull(coverage);
        assertEquals(org.hl7.fhir.r4.model.Coverage.CoverageStatus.CANCELLED, coverage.getStatus());
    }

    @Test
    @DisplayName("Deve descartar mensagens malformatadas sem lançar exceção")
    void shouldDiscardMalformedMessageSafely() {
        useCase.execute("NOT A VALID JSON");
        verifyNoInteractions(enrichmentRepository);
        verifyNoInteractions(rabbitTemplate);
    }
}

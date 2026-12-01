package com.tcc.worker.application.service;

import com.tcc.worker.domain.BeneficiarioEntity;
import com.tcc.worker.domain.ExameAnaliticoEntity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class FhirTranslationServiceTest {

    private FhirTranslationService translationService;

    @BeforeEach
    void setUp() {
        translationService = new FhirTranslationService();
    }

    @Test
    @DisplayName("Deve traduzir Bundle FHIR R4 para BeneficiarioEntity com sucesso")
    void shouldTranslateBundleToRelational() {
        String fhirBundleJson = """
        {
          "resourceType": "Bundle",
          "id": "Bundle-1001",
          "type": "message",
          "entry": [
            {
              "fullUrl": "Patient/1001",
              "resource": {
                "resourceType": "Patient",
                "id": "1001",
                "identifier": [
                  {
                    "system": "urn:system:legacy:id",
                    "value": "1001"
                  },
                  {
                    "system": "urn:system:legacy:pessoa",
                    "value": "2001"
                  },
                  {
                    "system": "urn:system:legacy:carteira",
                    "value": "00000000000010010"
                  }
                ]
              }
            },
            {
              "fullUrl": "Coverage/Cov-1001",
              "resource": {
                "resourceType": "Coverage",
                "id": "Cov-1001",
                "status": "active",
                "identifier": [
                  {
                    "system": "urn:system:legacy:contrato",
                    "value": "5001"
                  }
                ],
                "subscriber": {
                  "reference": "Patient/3001"
                },
                "beneficiary": {
                  "reference": "Patient/1001"
                },
                "relationship": {
                  "coding": [
                    {
                      "system": "urn:system:legacy:grau_dependencia",
                      "code": "0",
                      "display": "Titular"
                    }
                  ]
                },
                "period": {
                  "start": "2024-01-01T00:00:00Z",
                  "end": "2026-12-31T23:59:59Z"
                }
              }
            }
          ]
        }
        """;

        BeneficiarioEntity entity = translationService.translateBundleToRelational(fhirBundleJson);

        assertNotNull(entity);
        assertEquals(1001L, entity.getId());
        assertEquals(2001L, entity.getPessoa());
        assertEquals("00000000000010010", entity.getNumeroCarteira());
        assertEquals(5001L, entity.getContrato());
        assertEquals(3001L, entity.getTitular());
        assertTrue(entity.getAtivo());
        assertEquals("0", entity.getGrauDependencia());
        assertNotNull(entity.getDataInicioCobertura());
        assertNotNull(entity.getDataValidade());
        assertNotNull(entity.getDataAtualizacao());
        assertNotNull(entity.getCreatedAt());
    }

    @Test
    @DisplayName("Deve lançar IllegalArgumentException se o Bundle não contiver Patient ou Coverage")
    void shouldThrowExceptionWhenBundleIsIncomplete() {
        String invalidBundle = """
        {
          "resourceType": "Bundle",
          "id": "Bundle-empty",
          "type": "message",
          "entry": []
        }
        """;

        assertThrows(IllegalArgumentException.class, () -> translationService.translateBundleToRelational(invalidBundle));
    }

    @Test
    @DisplayName("Deve traduzir recurso FHIR Observation para ExameAnaliticoEntity com sucesso")
    void shouldTranslateObservationToRelational() {
        String observationJson = """
        {
          "resourceType": "Observation",
          "id": "10",
          "identifier": [
            {
              "system": "urn:system:legacy:exame",
              "value": "10"
            }
          ],
          "status": "final",
          "code": {
            "coding": [
              {
                "system": "http://loinc.org",
                "code": "2339-0",
                "display": "EX001"
              }
            ]
          },
          "subject": {
            "reference": "Patient/7"
          },
          "valueQuantity": {
            "value": 98.40,
            "unit": "mg/dL"
          }
        }
        """;

        ExameAnaliticoEntity entity = translationService.translateObservationToRelational(observationJson);

        assertNotNull(entity);
        assertEquals(10L, entity.getId());
        assertEquals(7L, entity.getIdPacienteFk());
        assertEquals("final", entity.getStatusObservacao());
        assertEquals("2339-0", entity.getCodLoinc());
        assertEquals("EX001", entity.getCodOriginal());
        assertEquals("EX001", entity.getDescricaoExame());
        assertEquals(new BigDecimal("98.40"), entity.getValorResultado());
        assertEquals("mg/dL", entity.getUnidadeMedida());
        assertNotNull(entity.getDataProcessamento());
    }

    @Test
    @DisplayName("Deve lançar IllegalArgumentException se o recurso FHIR Observation não possuir ID")
    void shouldThrowExceptionWhenObservationLacksId() {
        String noIdObservation = """
        {
          "resourceType": "Observation",
          "status": "final",
          "code": {
            "coding": [
              {
                "system": "http://loinc.org",
                "code": "2339-0"
              }
            ]
          }
        }
        """;

        assertThrows(IllegalArgumentException.class, () -> translationService.translateObservationToRelational(noIdObservation));
    }

    @Test
    @DisplayName("Deve traduzir Bundle FHIR com Coverage CANCELLED aplicando soft-delete (ativo=false e dataExclusao)")
    void shouldTranslateCancelledBundleWithSoftDelete() {
        String cancelledBundleJson = """
        {
          "resourceType": "Bundle",
          "id": "Bundle-2002",
          "type": "message",
          "entry": [
            {
              "fullUrl": "Patient/2002",
              "resource": {
                "resourceType": "Patient",
                "id": "2002",
                "identifier": [
                  {
                    "system": "urn:system:legacy:id",
                    "value": "2002"
                  },
                  {
                    "system": "urn:system:legacy:pessoa",
                    "value": "3002"
                  }
                ]
              }
            },
            {
              "fullUrl": "Coverage/Cov-2002",
              "resource": {
                "resourceType": "Coverage",
                "id": "Cov-2002",
                "status": "cancelled",
                "period": {
                  "start": "2023-01-01T00:00:00Z",
                  "end": "2026-06-30T23:59:59Z"
                }
              }
            }
          ]
        }
        """;

        BeneficiarioEntity entity = translationService.translateBundleToRelational(cancelledBundleJson);

        assertNotNull(entity);
        assertEquals(2002L, entity.getId());
        assertEquals(3002L, entity.getPessoa());
        assertFalse(entity.getAtivo());
        assertNotNull(entity.getDataExclusao());
        assertEquals(java.time.LocalDate.of(2026, 6, 30), entity.getDataExclusao());
    }
}

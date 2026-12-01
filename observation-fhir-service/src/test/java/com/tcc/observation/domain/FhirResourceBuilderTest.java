package com.tcc.observation.domain;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import org.hl7.fhir.r4.model.Observation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FhirResourceBuilderTest {

    private FhirResourceBuilder builder;

    @BeforeEach
    void setUp() {
        builder = new FhirResourceBuilder();
    }

    @Test
    @DisplayName("Deve construir recurso FHIR Observation com código LOINC mapeado para Glicose (EX001)")
    void shouldBuildObservationWithLoincForGlucose() {
        Observation obs = builder.buildObservation("101", "EX001", 110.5, "mg/dL", "42");

        assertNotNull(obs);
        assertEquals("101", obs.getId());
        assertEquals(Observation.ObservationStatus.FINAL, obs.getStatus());
        assertEquals("http://loinc.org", obs.getCode().getCodingFirstRep().getSystem());
        assertEquals("2339-0", obs.getCode().getCodingFirstRep().getCode());
        assertEquals("EX001", obs.getCode().getCodingFirstRep().getDisplay());
        assertEquals(110.5, obs.getValueQuantity().getValue().doubleValue());
        assertEquals("mg/dL", obs.getValueQuantity().getUnit());
        assertEquals("Patient/42", obs.getSubject().getReference());
    }

    @Test
    @DisplayName("Deve mapear códigos LOINC corretamente para Colesterol e Hemoglobina")
    void shouldMapLoincCodesCorrectly() {
        assertEquals("2339-0", builder.mapToLoinc("EX001"));
        assertEquals("2093-3", builder.mapToLoinc("EX002"));
        assertEquals("718-7", builder.mapToLoinc("HEMO01"));
        assertEquals("UNKNOWN", builder.mapToLoinc("COD_INEXISTENTE"));
        assertEquals("UNKNOWN", builder.mapToLoinc(null));
    }

    @Test
    @DisplayName("Deve construir recurso FHIR Observation a partir de DocumentContext e mapa de propriedades")
    void shouldBuildObservationFromDocumentContext() {
        String json = """
        {
            "payload": {
                "after": {
                    "id_exame": 555,
                    "cod_interno_clinica": "EX002",
                    "vl_resultado": 185.0,
                    "unidade_medida": "mg/dL",
                    "id_pac_fk": 88
                }
            }
        }
        """;

        DocumentContext context = JsonPath.parse(json);
        Map<String, String> mapping = new HashMap<>();
        mapping.put("id", "after.id_exame");
        mapping.put("code", "after.cod_interno_clinica");
        mapping.put("value", "after.vl_resultado");
        mapping.put("unit", "after.unidade_medida");
        mapping.put("patientId", "after.id_pac_fk");

        Observation obs = builder.buildObservation(context, "$.payload", mapping);

        assertNotNull(obs);
        assertEquals("555", obs.getId());
        assertEquals("2093-3", obs.getCode().getCodingFirstRep().getCode());
        assertEquals(185.0, obs.getValueQuantity().getValue().doubleValue());
        assertEquals("mg/dL", obs.getValueQuantity().getUnit());
        assertEquals("Patient/88", obs.getSubject().getReference());
    }
}

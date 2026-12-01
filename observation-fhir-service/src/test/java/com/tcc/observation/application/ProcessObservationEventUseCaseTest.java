package com.tcc.observation.application;

import com.tcc.observation.domain.FhirResourceBuilder;
import com.tcc.observation.infrastructure.ObservationMappingProperties;
import com.tcc.observation.infrastructure.RabbitConfig;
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
class ProcessObservationEventUseCaseTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    private FhirResourceBuilder fhirResourceBuilder;
    private ObservationMappingProperties mappingProperties;
    private ProcessObservationEventUseCase useCase;

    @BeforeEach
    void setUp() {
        fhirResourceBuilder = new FhirResourceBuilder();
        mappingProperties = new ObservationMappingProperties();

        Map<String, String> mapping = new HashMap<>();
        mapping.put("id", "after.id_exame");
        mapping.put("code", "after.cod_interno_clinica");
        mapping.put("value", "after.vl_resultado");
        mapping.put("unit", "after.unidade_medida");
        mapping.put("patientId", "after.id_pac_fk");
        mappingProperties.setMapping(mapping);

        useCase = new ProcessObservationEventUseCase(fhirResourceBuilder, mappingProperties, rabbitTemplate);
    }

    @Test
    @DisplayName("Deve processar evento CDC válido e publicar recurso FHIR Observation na fila RabbitMQ")
    void shouldProcessCdcEventAndPublishObservation() {
        String cdcPayload = """
        {
            "payload": {
                "op": "c",
                "source": {
                    "table": "t_exames_resultado"
                },
                "before": null,
                "after": {
                    "id_exame": 10,
                    "cod_interno_clinica": "EX001",
                    "vl_resultado": 98.4,
                    "unidade_medida": "mg/dL",
                    "id_pac_fk": 7
                }
            }
        }
        """;

        useCase.execute(cdcPayload);

        ArgumentCaptor<String> messageCaptor = ArgumentCaptor.forClass(String.class);
        verify(rabbitTemplate, times(1)).convertAndSend(eq(RabbitConfig.OUTPUT_QUEUE_NAME), messageCaptor.capture());

        String publishedJson = messageCaptor.getValue();
        assertNotNull(publishedJson);
        assertTrue(publishedJson.contains("\"resourceType\":\"Observation\"") || publishedJson.contains("\"resourceType\": \"Observation\""));
        assertTrue(publishedJson.contains("\"id\":\"10\"") || publishedJson.contains("\"id\": \"10\""));
        assertTrue(publishedJson.contains("\"system\":\"http://loinc.org\"") || publishedJson.contains("\"system\": \"http://loinc.org\""));
        assertTrue(publishedJson.contains("\"code\":\"2339-0\"") || publishedJson.contains("\"code\": \"2339-0\""));
        assertTrue(publishedJson.contains("\"reference\":\"Patient/7\"") || publishedJson.contains("\"reference\": \"Patient/7\""));
    }

    @Test
    @DisplayName("Deve descartar com segurança mensagens que não sejam JSON CDC")
    void shouldDiscardMalformedJsonWithoutThrowing() {
        assertDoesNotThrow(() -> useCase.execute("NOT A JSON STRING"));
        verifyNoInteractions(rabbitTemplate);
    }

    @Test
    @DisplayName("Deve ignorar eventos de outras tabelas ou operações não suportadas")
    void shouldIgnoreEventsFromOtherTables() {
        String otherTableEvent = """
        {
            "payload": {
                "op": "c",
                "source": {
                    "table": "outra_tabela"
                },
                "after": {
                    "id_exame": 10
                }
            }
        }
        """;

        useCase.execute(otherTableEvent);
        verifyNoInteractions(rabbitTemplate);
    }
}

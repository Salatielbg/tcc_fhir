package com.tcc.worker.infrastructure.messaging;

import com.tcc.worker.application.service.FhirTranslationService;
import com.tcc.worker.domain.ExameAnaliticoEntity;
import com.tcc.worker.infrastructure.repository.ExameAnaliticoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FhirObservationListenerTest {

    @Mock
    private FhirTranslationService translationService;

    @Mock
    private ExameAnaliticoRepository repository;

    private FhirObservationListener listener;

    @BeforeEach
    void setUp() {
        listener = new FhirObservationListener(translationService, repository);
    }

    @Test
    @DisplayName("Deve consumir evento FHIR Observation e persistir com sucesso no repositório")
    void shouldConsumeObservationAndSaveEntity() {
        String payload = "{\"resourceType\":\"Observation\",\"id\":\"10\"}";
        ExameAnaliticoEntity entity = new ExameAnaliticoEntity();
        entity.setId(10L);
        entity.setIdPacienteFk(7L);
        entity.setValorResultado(new BigDecimal("98.40"));

        when(translationService.translateObservationToRelational(payload)).thenReturn(entity);

        assertDoesNotThrow(() -> listener.consumeObservationEvent(payload));

        verify(translationService, times(1)).translateObservationToRelational(payload);
        verify(repository, times(1)).upsertExame(entity);
    }

    @Test
    @DisplayName("Deve lançar AmqpRejectAndDontRequeueException quando ocorrer falha no processamento para roteamento à DLQ")
    void shouldThrowAmqpRejectAndDontRequeueExceptionOnError() {
        String corruptedPayload = "{ corrupted json }";
        when(translationService.translateObservationToRelational(corruptedPayload))
                .thenThrow(new IllegalArgumentException("Formato inválido"));

        AmqpRejectAndDontRequeueException exception = assertThrows(
                AmqpRejectAndDontRequeueException.class,
                () -> listener.consumeObservationEvent(corruptedPayload)
        );

        assertNotNull(exception.getCause());
        assertEquals("Formato inválido", exception.getCause().getMessage());
        verify(repository, never()).upsertExame(any());
    }
}

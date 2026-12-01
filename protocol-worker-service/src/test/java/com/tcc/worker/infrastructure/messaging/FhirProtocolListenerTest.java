package com.tcc.worker.infrastructure.messaging;

import com.tcc.worker.application.service.FhirTranslationService;
import com.tcc.worker.domain.BeneficiarioEntity;
import com.tcc.worker.infrastructure.repository.BeneficiarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FhirProtocolListenerTest {

    @Mock
    private FhirTranslationService translationService;

    @Mock
    private BeneficiarioRepository repository;

    private FhirProtocolListener listener;

    @BeforeEach
    void setUp() {
        listener = new FhirProtocolListener(translationService, repository);
    }

    @Test
    @DisplayName("Deve consumir Bundle FHIR e persistir via UPSERT atômico no repositório")
    void shouldConsumeBundleAndUpsertEntity() {
        String payload = "{\"resourceType\":\"Bundle\",\"id\":\"Bundle-1\"}";
        BeneficiarioEntity entity = new BeneficiarioEntity();
        entity.setId(10001L);
        entity.setNumeroCarteira("100010000000001");

        when(translationService.translateBundleToRelational(payload)).thenReturn(entity);

        assertDoesNotThrow(() -> listener.consumeFhirEvent(payload));

        verify(translationService, times(1)).translateBundleToRelational(payload);
        verify(repository, times(1)).upsertBeneficiario(entity);
    }

    @Test
    @DisplayName("Deve lançar AmqpRejectAndDontRequeueException quando ocorrer erro de parsing no Bundle")
    void shouldThrowAmqpRejectAndDontRequeueExceptionOnError() {
        String corruptedPayload = "{ malformed bundle }";
        when(translationService.translateBundleToRelational(corruptedPayload))
                .thenThrow(new IllegalArgumentException("Bundle inválido"));

        AmqpRejectAndDontRequeueException exception = assertThrows(
                AmqpRejectAndDontRequeueException.class,
                () -> listener.consumeFhirEvent(corruptedPayload)
        );

        assertNotNull(exception.getCause());
        assertEquals("Bundle inválido", exception.getCause().getMessage());
        verify(repository, never()).upsertBeneficiario(any());
    }
}

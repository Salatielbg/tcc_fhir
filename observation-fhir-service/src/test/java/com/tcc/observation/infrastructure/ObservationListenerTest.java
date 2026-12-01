package com.tcc.observation.infrastructure;

import com.tcc.observation.application.ProcessObservationEventUseCase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ObservationListenerTest {

    @Mock
    private ProcessObservationEventUseCase useCase;

    @InjectMocks
    private ObservationListener listener;

    @Test
    @DisplayName("Deve delegar o payload ao useCase com sucesso")
    void shouldDelegateMessageToUseCase() {
        String testMessage = "{\"payload\": {}}";

        assertDoesNotThrow(() -> listener.handleObservationEvent(testMessage));
        verify(useCase, times(1)).execute(testMessage);
    }

    @Test
    @DisplayName("Deve lançar AmqpRejectAndDontRequeueException para direcionar mensagem à DLQ quando o useCase falhar")
    void shouldThrowAmqpRejectAndDontRequeueExceptionOnFailure() {
        String testMessage = "{\"invalid\": true}";
        doThrow(new RuntimeException("Simulated error")).when(useCase).execute(testMessage);

        AmqpRejectAndDontRequeueException exception = assertThrows(
                AmqpRejectAndDontRequeueException.class,
                () -> listener.handleObservationEvent(testMessage)
        );

        assertTrue(exception.getMessage().contains("Failed to process FHIR Observation Resource"));
        assertNotNull(exception.getCause());
    }
}

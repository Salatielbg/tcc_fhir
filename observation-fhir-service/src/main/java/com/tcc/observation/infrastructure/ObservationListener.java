package com.tcc.observation.infrastructure;

import com.tcc.observation.application.ProcessObservationEventUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class ObservationListener {

    private static final Logger log = LoggerFactory.getLogger(ObservationListener.class);
    private final ProcessObservationEventUseCase useCase;

    public ObservationListener(ProcessObservationEventUseCase useCase) {
        this.useCase = useCase;
    }

    @RabbitListener(queues = RabbitConfig.QUEUE_NAME)
    public void handleObservationEvent(String message) {
        log.info("Mensagem capturada pelo ObservationListener na fila '{}'", RabbitConfig.QUEUE_NAME);
        try {
            useCase.execute(message);
        } catch (Exception e) {
            log.error("Erro ao processar mensagem no ObservationListener. Encaminhando para DLQ: {}", e.getMessage(), e);
            throw new AmqpRejectAndDontRequeueException("Failed to process FHIR Observation Resource", e);
        }
    }
}

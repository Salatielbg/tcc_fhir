package com.tcc.patient.infrastructure;

import com.tcc.patient.application.ProcessPatientEventUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.messaging.handler.annotation.Headers;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class PatientListener {

    private static final Logger log = LoggerFactory.getLogger(PatientListener.class);
    private final ProcessPatientEventUseCase useCase;

    public PatientListener(ProcessPatientEventUseCase useCase) {
        this.useCase = useCase;
    }

    @RabbitListener(queues = RabbitConfig.QUEUE_NAME)
    public void handlePatientEvent(String message, @Headers Map<String, Object> headers) {
        log.info("Mensagem capturada pelo PatientListener na fila '{}'", RabbitConfig.QUEUE_NAME);
        try {
            useCase.execute(message, headers);
        } catch (Exception e) {
            log.error("Erro ao processar mensagem no PatientListener. Encaminhando para DLQ: {}", e.getMessage());
            // This exception ensures it goes to the DLQ instead of requeue
            throw new AmqpRejectAndDontRequeueException("Failed to process FHIR Resource", e);
        }
    }
}

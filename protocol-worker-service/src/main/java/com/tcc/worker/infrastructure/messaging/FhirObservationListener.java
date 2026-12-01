package com.tcc.worker.infrastructure.messaging;

import com.tcc.worker.application.service.FhirTranslationService;
import com.tcc.worker.domain.ExameAnaliticoEntity;
import com.tcc.worker.infrastructure.repository.ExameAnaliticoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class FhirObservationListener {

    private static final Logger log = LoggerFactory.getLogger(FhirObservationListener.class);
    private final FhirTranslationService translationService;
    private final ExameAnaliticoRepository repository;

    public FhirObservationListener(FhirTranslationService translationService, ExameAnaliticoRepository repository) {
        this.translationService = translationService;
        this.repository = repository;
    }

    @RabbitListener(queues = "${app.rabbitmq.queue.observation-generated:fhir.observation.gerado}")
    public void consumeObservationEvent(String payload) {
        try {
            log.info("Recebendo recurso FHIR Observation para processamento ACL...");
            ExameAnaliticoEntity entity = translationService.translateObservationToRelational(payload);
            repository.upsertExame(entity);
            log.info("Exame analítico ID {} salvo/atualizado com sucesso no schema RAW via UPSERT atômico.", entity.getId());
        } catch (Exception e) {
            log.error("Falha ao processar FHIR Observation. Encaminhando para DLQ. Causa: {}", e.getMessage());
            throw new AmqpRejectAndDontRequeueException("Payload Observation malformado ou erro de parsing", e);
        }
    }
}

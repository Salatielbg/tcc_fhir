package com.tcc.worker.infrastructure.messaging;

import com.tcc.worker.application.service.FhirTranslationService;
import com.tcc.worker.domain.BeneficiarioEntity;
import com.tcc.worker.infrastructure.repository.BeneficiarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class FhirProtocolListener {

    private static final Logger log = LoggerFactory.getLogger(FhirProtocolListener.class);
    private final FhirTranslationService translationService;
    private final BeneficiarioRepository repository;

    public FhirProtocolListener(FhirTranslationService translationService, BeneficiarioRepository repository) {
        this.translationService = translationService;
        this.repository = repository;
    }

    @RabbitListener(queues = "${app.rabbitmq.queue.fhir-generated}")
    public void consumeFhirEvent(String payload) {
        try {
            log.info("Recebendo Bundle FHIR para processamento ACL...");
            BeneficiarioEntity entity = translationService.translateBundleToRelational(payload);
            repository.upsertBeneficiario(entity);
            log.info("Beneficiario {} salvo/atualizado com sucesso no banco RAW via UPSERT atômico.", entity.getId());
        } catch (Exception e) {
            log.error("Falha ao processar payload FHIR. Movendo para DLQ. Causa: {}", e.getMessage());
            throw new AmqpRejectAndDontRequeueException("Mensagem malformada ou erro de parsing", e);
        }
    }
}

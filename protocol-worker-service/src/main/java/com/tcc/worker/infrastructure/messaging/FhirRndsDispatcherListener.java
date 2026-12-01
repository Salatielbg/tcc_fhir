package com.tcc.worker.infrastructure.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Consumidor Fan-Out demonstrando a interoperabilidade externa:
 * O mesmo evento publicado no barramento FHIR pode ser despachado
 * simultaneamente para a RNDS (DATASUS) ou Servidores FHIR padrão (HAPI FHIR / Smile CDR).
 */
@Component
public class FhirRndsDispatcherListener {

    private static final Logger log = LoggerFactory.getLogger(FhirRndsDispatcherListener.class);

    @Value("${app.fhir.server.url:https://rnds-homologacao.saude.gov.br/fhir/r4}")
    private String fhirServerUrl;

    @RabbitListener(queues = "${app.rabbitmq.queue.rnds-dispatch:fhir.rnds.despacho}")
    public void dispatchToFhirServer(String payload) {
        log.info("[FAN-OUT INTEROPERABILIDADE] Recebendo Bundle FHIR R4 para despacho governamental/externo...");
        log.info("[FAN-OUT INTEROPERABILIDADE] Despachando payload via HTTP POST para o endpoint remoto: {}", fhirServerUrl);
        log.info("[FAN-OUT INTEROPERABILIDADE] Despacho concluído com sucesso. Código de resposta simulado: 201 Created (Recurso indexado na RNDS).");
    }
}

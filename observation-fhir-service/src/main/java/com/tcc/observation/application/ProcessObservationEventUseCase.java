package com.tcc.observation.application;

import ca.uhn.fhir.context.FhirContext;
import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import com.tcc.observation.domain.FhirResourceBuilder;
import com.tcc.observation.infrastructure.ObservationMappingProperties;
import com.tcc.observation.infrastructure.RabbitConfig;
import org.hl7.fhir.r4.model.Observation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class ProcessObservationEventUseCase {

    private static final Logger log = LoggerFactory.getLogger(ProcessObservationEventUseCase.class);

    private final FhirResourceBuilder fhirResourceBuilder;
    private final ObservationMappingProperties mappingProperties;
    private final RabbitTemplate rabbitTemplate;
    private final FhirContext fhirContext;

    @Autowired
    public ProcessObservationEventUseCase(FhirResourceBuilder fhirResourceBuilder,
                                         ObservationMappingProperties mappingProperties,
                                         RabbitTemplate rabbitTemplate,
                                         FhirContext fhirContext) {
        this.fhirResourceBuilder = fhirResourceBuilder;
        this.mappingProperties = mappingProperties;
        this.rabbitTemplate = rabbitTemplate;
        this.fhirContext = fhirContext;
    }

    public ProcessObservationEventUseCase(FhirResourceBuilder fhirResourceBuilder,
                                         ObservationMappingProperties mappingProperties,
                                         RabbitTemplate rabbitTemplate) {
        this(fhirResourceBuilder, mappingProperties, rabbitTemplate, FhirContext.forR4());
    }

    public void execute(String message) {
        String prefix = message.contains("\"payload\":") ? "$.payload" : "$";

        String op;
        String table;
        try {
            op = JsonPath.read(message, prefix + ".op");
            table = JsonPath.read(message, prefix + ".source.table");
        } catch (Exception parseEx) {
            log.warn("Mensagem descartada no Observation Service. Formato não compatível com CDC Debezium: {}", message);
            return;
        }

        log.info("Evento CDC capturado no Observation Service: OP={}, TABELA={}", op, table);

        if (("c".equals(op) || "u".equals(op) || "r".equals(op)) && "t_exames_resultado".equalsIgnoreCase(table)) {
            try {
                DocumentContext context = JsonPath.parse(message);

                Observation observation = fhirResourceBuilder.buildObservation(
                        context,
                        prefix,
                        mappingProperties.getMapping()
                );

                String fhirJson = fhirContext.newJsonParser().setPrettyPrint(false).encodeResourceToString(observation);

                rabbitTemplate.convertAndSend(RabbitConfig.OUTPUT_QUEUE_NAME, fhirJson);

                log.info("Recurso FHIR Observation gerado e publicado com sucesso na fila '{}' para o exame ID: {}",
                        RabbitConfig.OUTPUT_QUEUE_NAME, observation.getIdElement().getIdPart());
            } catch (Exception e) {
                log.error("Falha na construção ou despacho do recurso FHIR Observation: {}", e.getMessage(), e);
                throw new RuntimeException("Falha ao processar evento de observação", e);
            }
        } else {
            log.debug("Evento ignorado (operação '{}' ou tabela '{}' não processável por este serviço)", op, table);
        }
    }
}

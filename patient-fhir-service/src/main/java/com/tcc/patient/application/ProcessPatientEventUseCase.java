package com.tcc.patient.application;

import ca.uhn.fhir.context.FhirContext;
import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import com.tcc.patient.domain.FhirResourceBuilder;
import com.tcc.patient.infrastructure.FhirMappingProperties;
import com.tcc.patient.infrastructure.DynamicEnrichmentRepository;
import org.hl7.fhir.r4.model.Bundle;
import org.hl7.fhir.r4.model.Coverage;
import org.hl7.fhir.r4.model.Patient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class ProcessPatientEventUseCase {

    private static final Logger log = LoggerFactory.getLogger(ProcessPatientEventUseCase.class);
    private final DynamicEnrichmentRepository enrichmentRepository;
    private final FhirMappingProperties mappingProperties;
    private final FhirResourceBuilder fhirResourceBuilder;
    private final RabbitTemplate rabbitTemplate;
    private final FhirContext fhirContext;
    private final TenantResolver tenantResolver;

    @Autowired
    public ProcessPatientEventUseCase(DynamicEnrichmentRepository enrichmentRepository, 
                                      FhirMappingProperties mappingProperties, 
                                      FhirResourceBuilder fhirResourceBuilder,
                                      RabbitTemplate rabbitTemplate,
                                      FhirContext fhirContext,
                                      TenantResolver tenantResolver) {
        this.enrichmentRepository = enrichmentRepository;
        this.mappingProperties = mappingProperties;
        this.fhirResourceBuilder = fhirResourceBuilder;
        this.rabbitTemplate = rabbitTemplate;
        this.fhirContext = fhirContext;
        this.tenantResolver = tenantResolver;
    }

    public ProcessPatientEventUseCase(DynamicEnrichmentRepository enrichmentRepository, 
                                      FhirMappingProperties mappingProperties, 
                                      FhirResourceBuilder fhirResourceBuilder,
                                      RabbitTemplate rabbitTemplate) {
        this(enrichmentRepository, mappingProperties, fhirResourceBuilder, rabbitTemplate, FhirContext.forR4(), new TenantResolver("clinica-123"));
    }

    public void execute(String message) {
        execute(message, java.util.Collections.emptyMap());
    }

    public void execute(String message, Map<String, Object> headers) {
        String prefix = message.contains("\"payload\":") ? "$.payload" : "$";
        
        try {
            String op;
            String table;
            try {
                op = JsonPath.read(message, prefix + ".op");
                table = JsonPath.read(message, prefix + ".source.table");
            } catch (Exception parseEx) {
                log.warn("Erro de parsing no evento. Mensagem não é um JSON válido do Debezium: {}", message);
                return; // Descarta a mensagem mal formatada (ex: string manual na fila)
            }
            
            log.info("Evento CDC recebido: OP={}, TABELA={}", op, table);
            
            if (("c".equals(op) || "u".equals(op) || "r".equals(op) || "d".equals(op)) && 
                "tb_beneficiario".equalsIgnoreCase(table)) {
                
                String clientTenantId = tenantResolver.resolveTenant(message, headers);
                log.info("Tenant resolvido dinamicamente para o evento: '{}'", clientTenantId);
                
                // Enriquecimento do Payload com dados satélites (nested map)
                Map<String, Object> enrichedPayload = enrichmentRepository.enrichUserData(message, clientTenantId);
                
                // Transforma em DocumentContext para extração via JsonPath no Builder
                DocumentContext context = JsonPath.parse(enrichedPayload);
                
                Patient patient = fhirResourceBuilder.buildPatient(context, mappingProperties.getPatient());
                Coverage coverage = fhirResourceBuilder.buildCoverage(context, mappingProperties.getCoverage());
                
                // Construir o Bundle encapsulando Patient e Coverage
                Bundle bundle = new Bundle();
                bundle.setType(Bundle.BundleType.MESSAGE);
                bundle.setId("Bundle-" + patient.getIdElement().getIdPart());
                
                bundle.addEntry().setResource(patient).setFullUrl("Patient/" + patient.getIdElement().getIdPart());
                bundle.addEntry().setResource(coverage).setFullUrl("Coverage/" + coverage.getIdElement().getIdPart());
                
                log.info("Bundle FHIR R4 gerado com sucesso para paciente ID: {}", patient.getIdElement().getIdPart());
                
                String bundleJson = fhirContext.newJsonParser().setPrettyPrint(false).encodeResourceToString(bundle);
                
                // Publica o Bundle JSON para o Worker consumir
                rabbitTemplate.convertAndSend("fhir.protocolo.gerado", bundleJson);
                log.info("Bundle FHIR publicado com sucesso na fila 'fhir.protocolo.gerado'");
            }
        } catch (Exception e) {
            log.error("Falha ao processar evento CDC: {}", e.getMessage(), e);
            throw new RuntimeException("Falha ao processar evento", e);
        }
    }
}

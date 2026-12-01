package com.tcc.worker.infrastructure.config;

import ca.uhn.fhir.context.FhirContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuração centralizada do HAPI FHIR Context para o protocol-worker-service.
 * O FhirContext é uma estrutura pesada e thread-safe que deve ser compartilhada
 * como singleton global na JVM para desempacotamento de recursos FHIR.
 */
@Configuration
public class FhirConfig {

    @Bean
    public FhirContext fhirContext() {
        return FhirContext.forR4();
    }
}

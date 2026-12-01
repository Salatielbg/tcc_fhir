package com.tcc.observation.infrastructure;

import ca.uhn.fhir.context.FhirContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuração centralizada do HAPI FHIR Context para o observation-fhir-service.
 * O FhirContext é uma estrutura de metadados pesada e thread-safe, projetada
 * pela biblioteca HAPI FHIR para ser compartilhada como singleton global na JVM.
 */
@Configuration
public class FhirConfig {

    @Bean
    public FhirContext fhirContext() {
        return FhirContext.forR4();
    }
}

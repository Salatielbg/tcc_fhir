package com.tcc.worker.infrastructure.config;

import ca.uhn.fhir.context.FhirContext;
import ca.uhn.fhir.context.FhirVersionEnum;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class FhirConfigTest {

    @Test
    @DisplayName("Deve inicializar o FhirContext configurado para FHIR Release 4 no Worker Service")
    void shouldProvideFhirContextForR4() {
        FhirConfig config = new FhirConfig();
        FhirContext context = config.fhirContext();

        assertNotNull(context);
        assertEquals(FhirVersionEnum.R4, context.getVersion().getVersion());
    }
}

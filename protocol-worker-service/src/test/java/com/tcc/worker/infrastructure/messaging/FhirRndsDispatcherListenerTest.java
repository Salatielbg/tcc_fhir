package com.tcc.worker.infrastructure.messaging;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

class FhirRndsDispatcherListenerTest {

    @Test
    @DisplayName("Deve consumir evento FHIR para despacho externo sem lançar exceções")
    void shouldDispatchToFhirServerSuccessfully() {
        FhirRndsDispatcherListener listener = new FhirRndsDispatcherListener();
        String sampleBundle = "{\"resourceType\":\"Bundle\",\"type\":\"message\",\"id\":\"Bundle-Test\"}";

        assertDoesNotThrow(() -> listener.dispatchToFhirServer(sampleBundle));
    }
}

package com.tcc.patient.infrastructure.web;

import io.swagger.v3.oas.models.OpenAPI;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OpenApiConfigTest {

    @Test
    @DisplayName("Deve configurar metadados do OpenAPI corretamente com informações do TCC")
    void deveConfigurarOpenApiCorretamente() {
        OpenApiConfig config = new OpenApiConfig();
        OpenAPI openAPI = config.customOpenAPI();

        assertNotNull(openAPI);
        assertNotNull(openAPI.getInfo());
        assertEquals("TCC II - API de Interoperabilidade CDC-to-FHIR", openAPI.getInfo().getTitle());
        assertEquals("1.0.0", openAPI.getInfo().getVersion());
        assertTrue(openAPI.getInfo().getDescription().contains("Control Plane"));
        assertEquals("Salatiel Bonfim Gomes", openAPI.getInfo().getContact().getName());
        assertEquals("salatielbgomes@gmail.com", openAPI.getInfo().getContact().getEmail());

        assertNotNull(openAPI.getServers());
        assertEquals(2, openAPI.getServers().size());
        assertEquals("http://localhost:8081", openAPI.getServers().get(0).getUrl());
        assertEquals("http://localhost:8080/paciente", openAPI.getServers().get(1).getUrl());
    }
}

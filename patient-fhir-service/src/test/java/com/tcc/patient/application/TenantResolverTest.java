package com.tcc.patient.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TenantResolverTest {

    private TenantResolver tenantResolver;

    @BeforeEach
    void setUp() {
        tenantResolver = new TenantResolver("clinica-default");
    }

    @Test
    @DisplayName("Deve resolver tenant a partir do header AMQP tenant_id")
    void shouldResolveTenantFromAmqpHeaderTenantId() {
        Map<String, Object> headers = new HashMap<>();
        headers.put("tenant_id", "clinica-sp");

        String tenant = tenantResolver.resolveTenant("{}", headers);
        assertEquals("clinica-sp", tenant);
    }

    @Test
    @DisplayName("Deve resolver tenant a partir do header AMQP x-tenant-id")
    void shouldResolveTenantFromAmqpHeaderXTenantId() {
        Map<String, Object> headers = new HashMap<>();
        headers.put("x-tenant-id", "clinica-rj");

        String tenant = tenantResolver.resolveTenant("{}", headers);
        assertEquals("clinica-rj", tenant);
    }

    @Test
    @DisplayName("Deve resolver tenant a partir de campo explícito no payload JSON")
    void shouldResolveTenantFromPayloadField() {
        String jsonWithTenant = """
        {
          "payload": {
            "tenant_id": "hospital-central",
            "op": "c"
          }
        }
        """;

        String tenant = tenantResolver.resolveTenant(jsonWithTenant);
        assertEquals("hospital-central", tenant);
    }

    @Test
    @DisplayName("Deve resolver tenant contextualmente a partir do source.schema Debezium")
    void shouldResolveTenantFromDebeziumSchema() {
        String debeziumEvent = """
        {
          "payload": {
            "source": {
              "schema": "operadora",
              "table": "tb_beneficiario"
            }
          }
        }
        """;

        String tenant = tenantResolver.resolveTenant(debeziumEvent);
        assertEquals("clinica-123", tenant);
    }

    @Test
    @DisplayName("Deve retornar tenant default configurado quando não houver metadados")
    void shouldFallbackToConfiguredDefaultTenant() {
        String minimalJson = "{\"payload\":{\"op\":\"c\"}}";

        String tenant = tenantResolver.resolveTenant(minimalJson);
        assertEquals("clinica-default", tenant);
    }
}

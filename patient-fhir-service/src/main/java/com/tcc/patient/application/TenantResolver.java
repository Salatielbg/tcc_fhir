package com.tcc.patient.application;

import com.jayway.jsonpath.JsonPath;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Resolvedor dinâmico de identificador de Tenant para ingestão de eventos CDC.
 * Segue ordem de precedência:
 * 1. Header AMQP explícito (tenant_id ou x-tenant-id)
 * 2. Campo explícito no corpo do JSON ($.tenant_id ou $.payload.tenant_id)
 * 3. Mapeamento contextual pelo schema Debezium (source.schema: operadora -> clinica-123)
 * 4. Fallback para default configurado via application.yml (app.tenant.default-id)
 */
@Component
public class TenantResolver {

    private static final Logger log = LoggerFactory.getLogger(TenantResolver.class);

    private final String defaultTenantId;

    public TenantResolver(@Value("${app.tenant.default-id:clinica-123}") String defaultTenantId) {
        this.defaultTenantId = defaultTenantId;
    }

    public String resolveTenant(String rawJson, Map<String, Object> headers) {
        // 1. Verificação em headers AMQP
        if (headers != null) {
            Object headerTenant = headers.get("tenant_id");
            if (headerTenant == null) {
                headerTenant = headers.get("x-tenant-id");
            }
            if (headerTenant != null && !headerTenant.toString().trim().isEmpty()) {
                String tenant = headerTenant.toString().trim();
                log.debug("Tenant resolvido via AMQP Header: {}", tenant);
                return tenant;
            }
        }

        return resolveTenant(rawJson);
    }

    public String resolveTenant(String rawJson) {
        if (rawJson == null || rawJson.trim().isEmpty()) {
            return defaultTenantId;
        }

        try {
            String prefix = rawJson.contains("\"payload\":") ? "$.payload" : "$";

            // 2. Verificação no corpo do JSON ($.tenant_id ou $.payload.tenant_id)
            try {
                String explicitTenant = JsonPath.read(rawJson, prefix + ".tenant_id");
                if (explicitTenant != null && !explicitTenant.trim().isEmpty()) {
                    log.debug("Tenant resolvido via campo explícito do JSON: {}", explicitTenant);
                    return explicitTenant.trim();
                }
            } catch (Exception ignored) {
                // Campo opcional no payload
            }

            // 3. Resolução contextual via Debezium source.schema
            try {
                String schema = JsonPath.read(rawJson, prefix + ".source.schema");
                if (schema != null && !schema.trim().isEmpty()) {
                    String mapped = mapSchemaToTenant(schema.trim());
                    if (mapped != null) {
                        log.debug("Tenant resolvido via source.schema '{}': {}", schema, mapped);
                        return mapped;
                    }
                }
            } catch (Exception ignored) {
                // Metadado opcional
            }

        } catch (Exception e) {
            log.debug("Não foi possível extrair tenant dinâmico do payload, usando default: {}", e.getMessage());
        }

        // 4. Fallback padrão configurado
        return defaultTenantId;
    }

    private String mapSchemaToTenant(String schema) {
        if ("operadora".equalsIgnoreCase(schema)) {
            return "clinica-123";
        }
        return null;
    }

    public String getDefaultTenantId() {
        return defaultTenantId;
    }
}

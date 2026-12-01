package com.tcc.observation.infrastructure;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

@Configuration
@ConfigurationProperties(prefix = "observation")
public class ObservationMappingProperties {

    private Map<String, String> mapping = new HashMap<>();

    public Map<String, String> getMapping() {
        return mapping;
    }

    public void setMapping(Map<String, String> mapping) {
        this.mapping = mapping;
    }

    public String getId() {
        return mapping.get("id");
    }

    public String getCode() {
        return mapping.get("code");
    }

    public String getValue() {
        return mapping.get("value");
    }

    public String getUnit() {
        return mapping.get("unit");
    }

    public String getPatientId() {
        return mapping.get("patientId");
    }
}

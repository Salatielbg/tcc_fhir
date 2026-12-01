package com.tcc.patient.infrastructure;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;

import java.util.Map;

@Configuration
@PropertySource(value = "classpath:fhir-mapping.yml", factory = YamlPropertySourceFactory.class)
@ConfigurationProperties(prefix = "fhir.mapping")
public class FhirMappingProperties {
    private Map<String, String> patient;
    private Map<String, String> coverage;

    public Map<String, String> getPatient() { return patient; }
    public void setPatient(Map<String, String> patient) { this.patient = patient; }
    
    public Map<String, String> getCoverage() { return coverage; }
    public void setCoverage(Map<String, String> coverage) { this.coverage = coverage; }
}

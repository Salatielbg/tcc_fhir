package com.tcc.observation.domain;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.PathNotFoundException;
import org.hl7.fhir.r4.model.Observation;
import org.hl7.fhir.r4.model.Quantity;
import org.hl7.fhir.r4.model.Reference;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

@Component
public class FhirResourceBuilder {

    public Observation buildObservation(String id, String clinicCode, Double resultValue, String unit, String patientId) {
        Observation observation = new Observation();

        if (id != null && !id.trim().isEmpty()) {
            observation.setId(id);
            observation.addIdentifier()
                    .setSystem("urn:system:legacy:exame")
                    .setValue(id);
        }

        observation.setStatus(Observation.ObservationStatus.FINAL);

        // Tradução semântica do código proprietário/local para terminologia internacional LOINC
        String loincCode = mapToLoinc(clinicCode);
        observation.getCode().addCoding()
                .setSystem("http://loinc.org")
                .setCode(loincCode)
                .setDisplay(clinicCode != null ? clinicCode : "UNKNOWN");

        if (resultValue != null) {
            Quantity quantity = new Quantity();
            quantity.setValue(BigDecimal.valueOf(resultValue));
            if (unit != null) {
                quantity.setUnit(unit);
            }
            observation.setValue(quantity);
        }

        if (patientId != null && !patientId.trim().isEmpty()) {
            observation.setSubject(new Reference("Patient/" + patientId));
        }

        return observation;
    }

    public Observation buildObservation(DocumentContext context, String prefix, Map<String, String> mapping) {
        String idPath = resolvePath(prefix, mapping.get("id"));
        String codePath = resolvePath(prefix, mapping.get("code"));
        String valuePath = resolvePath(prefix, mapping.get("value"));
        String unitPath = resolvePath(prefix, mapping.get("unit"));
        String patientIdPath = resolvePath(prefix, mapping.get("patientId"));

        String id = getFromPath(context, idPath);
        String clinicCode = getFromPath(context, codePath);
        Double resultValue = getDoubleFromPath(context, valuePath);
        String unit = getFromPath(context, unitPath);
        String patientId = getFromPath(context, patientIdPath);

        return buildObservation(id, clinicCode, resultValue, unit, patientId);
    }

    private String resolvePath(String prefix, String path) {
        if (path == null || path.trim().isEmpty()) return null;
        if (path.startsWith("$")) return path;
        return prefix + "." + path;
    }

    private String getFromPath(DocumentContext context, String path) {
        if (path == null || path.isEmpty()) return null;
        try {
            Object val = context.read(path);
            return val != null ? String.valueOf(val) : null;
        } catch (PathNotFoundException e) {
            return null;
        }
    }

    private Double getDoubleFromPath(DocumentContext context, String path) {
        if (path == null || path.isEmpty()) return null;
        try {
            Object val = context.read(path);
            if (val instanceof Number) {
                return ((Number) val).doubleValue();
            } else if (val instanceof String) {
                return Double.parseDouble((String) val);
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    public String mapToLoinc(String clinicCode) {
        if (clinicCode == null) return "UNKNOWN";
        switch (clinicCode.trim().toUpperCase()) {
            case "EX001":
                return "2339-0"; // Glucose [Mass/volume] in Blood
            case "EX002":
                return "2093-3"; // Cholesterol [Mass/volume] in Serum or Plasma
            case "HEMO01":
                return "718-7";  // Hemoglobin [Mass/volume] in Blood
            default:
                return "UNKNOWN";
        }
    }
}

package com.tcc.patient.domain;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.PathNotFoundException;
import org.hl7.fhir.r4.model.*;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.Map;

@Component
public class FhirResourceBuilder {

    public Patient buildPatient(DocumentContext context, Map<String, String> mapping) {
        Patient patient = new Patient();
        
        // ID Lógico do Recurso
        String userId = getFromPath(context, mapping.get("id"));
        if (userId != null) {
            patient.setId(userId);
            patient.addIdentifier().setSystem("urn:system:legacy:id").setValue(userId);
        }

        // Identificador da Pessoa (PESSOA)
        String pessoaId = getFromPath(context, mapping.get("pessoa"));
        if (pessoaId != null) {
            patient.addIdentifier().setSystem("urn:system:legacy:pessoa").setValue(pessoaId);
        }

        // Número da Carteira com RPAD ('0', 17)
        String codiUsua = getFromPath(context, mapping.get("carteira"));
        if (codiUsua != null) {
            String carteira = rpad(codiUsua, 17, '0');
            patient.addIdentifier().setSystem("urn:system:legacy:carteira").setValue(carteira);
        }

        // Fallback para evitar erro do HAPI FHIR se tudo for nulo
        if (userId == null && pessoaId == null && codiUsua == null) {
             patient.setId("0");
             patient.addIdentifier().setSystem("urn:system:legacy:id").setValue("0");
        }

        return patient;
    }

    public Coverage buildCoverage(DocumentContext context, Map<String, String> mapping) {
        Coverage coverage = new Coverage();
        
        String userId = getFromPath(context, mapping.get("id"));
        if (userId != null) {
            coverage.setId("Cov-" + userId);
            coverage.setBeneficiary(new Reference("Patient/" + userId));
        } else {
            coverage.setId("Cov-0");
            coverage.setBeneficiary(new Reference("Patient/0"));
        }

        // Contrato (NNUMETITU)
        String contratoId = getFromPath(context, mapping.get("subscriberId"));
        if (contratoId != null) {
            coverage.addIdentifier().setSystem("urn:system:legacy:contrato").setValue(contratoId);
        }

        // Titular (NTITUUSUA) - Representado como Subscriber
        String titularId = getFromPath(context, mapping.get("titular"));
        if (titularId != null) {
            coverage.setSubscriber(new Reference("Patient/" + titularId));
        }

        // Regra de Status (Ativo/Inativo)
        String situacao = getFromPath(context, mapping.get("status"));
        Date dataSituacao = getDateFromPath(context, mapping.get("statusDate"));
        Date now = new Date();
        
        boolean isActive = "A".equals(situacao) || 
                          (("C".equals(situacao) || "M".equals(situacao)) && dataSituacao != null && dataSituacao.after(now));
        
        coverage.setStatus(isActive ? Coverage.CoverageStatus.ACTIVE : Coverage.CoverageStatus.CANCELLED);

        // Período de Cobertura (Datas)
        Period period = new Period();
        Date dataInicio = getDateFromPath(context, mapping.get("periodStart"));
        Date dataValidade = getDateFromPath(context, mapping.get("periodEnd"));
        
        if (dataInicio != null) period.setStart(dataInicio);
        if (dataValidade != null) {
            period.setEnd(dataValidade);
        } else if (!isActive && dataSituacao != null) {
            period.setEnd(dataSituacao);
        }
        if (period.hasStart() || period.hasEnd()) {
            coverage.setPeriod(period);
        }

        // Grau de Dependência
        String grauUsua = getFromPath(context, mapping.get("dependent"));
        if (grauUsua != null) {
            String fhirRelationshipCode = mapGrauDependencia(grauUsua);
            coverage.getRelationship().addCoding()
                    .setSystem("urn:system:legacy:grau_dependencia")
                    .setCode(fhirRelationshipCode)
                    .setDisplay("Mapped from: " + grauUsua);
        }

        return coverage;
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
    
    private Date getDateFromPath(DocumentContext context, String path) {
        if (path == null || path.isEmpty()) return null;
        try {
            Object val = context.read(path);
            if (val instanceof Date) {
                return (Date) val;
            }
            if (val instanceof Number) {
                long rawVal = ((Number) val).longValue();
                // Debezium serializa colunas DATE do PostgreSQL como epoch days (ex.: 18262 = 2020-01-01)
                if (Math.abs(rawVal) < 10_000_000L) {
                    return Date.from(LocalDate.ofEpochDay(rawVal).atStartOfDay(ZoneId.systemDefault()).toInstant());
                }
                if (Math.abs(rawVal) > 100_000_000_000_000L) {
                    rawVal = rawVal / 1000L;
                }
                return Date.from(Instant.ofEpochMilli(rawVal));
            }
            if (val instanceof String str && !str.isBlank()) {
                try {
                    return Date.from(LocalDate.parse(str).atStartOfDay(ZoneId.systemDefault()).toInstant());
                } catch (Exception e1) {
                    try {
                        return Date.from(Instant.parse(str));
                    } catch (Exception ignored) {}
                }
            }
            return null;
        } catch (PathNotFoundException e) {
            return null;
        }
    }

    private String rpad(String str, int length, char padChar) {
        if (str == null) return null;
        if (str.length() >= length) return str;
        StringBuilder sb = new StringBuilder(str);
        while (sb.length() < length) {
            sb.append(padChar);
        }
        return sb.toString();
    }

    private String mapGrauDependencia(String grau) {
        switch (grau.toUpperCase()) {
            case "X": return "0";
            case "E": 
            case "J": return "2";
            case "F": 
            case "H": return "10";
            case "P": 
            case "M": return "50";
            case "S": return "52";
            default: return "60";
        }
    }
}

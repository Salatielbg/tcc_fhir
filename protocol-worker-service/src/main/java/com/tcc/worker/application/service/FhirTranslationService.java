package com.tcc.worker.application.service;

import ca.uhn.fhir.context.FhirContext;
import ca.uhn.fhir.parser.IParser;
import com.tcc.worker.domain.BeneficiarioEntity;
import com.tcc.worker.domain.ExameAnaliticoEntity;
import org.hl7.fhir.r4.model.Bundle;
import org.hl7.fhir.r4.model.Coverage;
import org.hl7.fhir.r4.model.Identifier;
import org.hl7.fhir.r4.model.Observation;
import org.hl7.fhir.r4.model.Patient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;

@Service
public class FhirTranslationService {

    private final FhirContext fhirContext;
    private final IParser fhirParser;

    @Autowired
    public FhirTranslationService(FhirContext fhirContext) {
        this.fhirContext = fhirContext;
        this.fhirParser = fhirContext.newJsonParser();
    }

    public FhirTranslationService() {
        this(FhirContext.forR4());
    }

    public FhirContext getFhirContext() {
        return fhirContext;
    }

    public IParser getFhirParser() {
        return fhirParser;
    }

    public BeneficiarioEntity translateBundleToRelational(String fhirBundleJson) {
        Bundle bundle = fhirParser.parseResource(Bundle.class, fhirBundleJson);
        BeneficiarioEntity beneficiario = new BeneficiarioEntity();

        Patient patient = null;
        Coverage coverage = null;

        for (Bundle.BundleEntryComponent entry : bundle.getEntry()) {
            if (entry.getResource() instanceof Patient p) patient = p;
            if (entry.getResource() instanceof Coverage c) coverage = c;
        }

        if (patient == null || coverage == null) {
            throw new IllegalArgumentException("O Bundle FHIR deve conter pelo menos um Patient e um Coverage.");
        }

        // Mapeamento do Patient
        beneficiario.setId(extractLongIdentifier(patient, "urn:system:legacy:id"));
        beneficiario.setPessoa(extractLongIdentifier(patient, "urn:system:legacy:pessoa"));
        
        String carteira = extractStringIdentifier(patient, "urn:system:legacy:carteira");
        if (carteira != null) beneficiario.setNumeroCarteira(carteira);

        // Mapeamento do Coverage
        beneficiario.setContrato(extractLongIdentifier(coverage, "urn:system:legacy:contrato"));
        
        if (coverage.hasSubscriber() && coverage.getSubscriber().getReference() != null) {
            String titularRef = coverage.getSubscriber().getReference().replace("Patient/", "");
            beneficiario.setTitular(parseLongSafe(titularRef));
        }

        boolean isActive = coverage.getStatus() == Coverage.CoverageStatus.ACTIVE;
        beneficiario.setAtivo(isActive);

        if (coverage.hasPeriod()) {
            beneficiario.setDataInicioCobertura(toLocalDate(coverage.getPeriod().getStart()));
            beneficiario.setDataValidade(toLocalDate(coverage.getPeriod().getEnd()));
        }

        if (!isActive) {
            // Caso Coverage seja cancelado/inativo, propaga dataExclusao para soft-delete relacional
            if (coverage.hasPeriod() && coverage.getPeriod().getEnd() != null) {
                beneficiario.setDataExclusao(toLocalDate(coverage.getPeriod().getEnd()));
            } else {
                beneficiario.setDataExclusao(LocalDate.now());
            }
        } else {
            beneficiario.setDataExclusao(null);
        }

        if (coverage.hasRelationship() && !coverage.getRelationship().getCoding().isEmpty()) {
            beneficiario.setGrauDependencia(coverage.getRelationship().getCodingFirstRep().getCode());
        }

        beneficiario.setDataAtualizacao(LocalDateTime.now());
        beneficiario.setCreatedAt(LocalDateTime.now());
        beneficiario.setGrupo(1); // Fixo/Mapeado conforme Tenant/Business rule

        return beneficiario;
    }

    private Long extractLongIdentifier(org.hl7.fhir.r4.model.DomainResource resource, String system) {
        return parseLongSafe(extractStringIdentifier(resource, system));
    }

    private String extractStringIdentifier(org.hl7.fhir.r4.model.DomainResource resource, String system) {
        if (resource instanceof Patient p) {
            return p.getIdentifier().stream()
                    .filter(id -> system.equals(id.getSystem()))
                    .map(Identifier::getValue)
                    .findFirst().orElse(null);
        } else if (resource instanceof Coverage c) {
            return c.getIdentifier().stream()
                    .filter(id -> system.equals(id.getSystem()))
                    .map(Identifier::getValue)
                    .findFirst().orElse(null);
        }
        return null;
    }

    private Long parseLongSafe(String value) {
        try {
            return value != null ? Long.parseLong(value) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private LocalDate toLocalDate(Date date) {
        if (date == null) return null;
        return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    private LocalDateTime toLocalDateTime(Date date) {
        if (date == null) return null;
        return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();
    }

    public ExameAnaliticoEntity translateObservationToRelational(String fhirObservationJson) {
        Observation obs = fhirParser.parseResource(Observation.class, fhirObservationJson);
        ExameAnaliticoEntity entity = new ExameAnaliticoEntity();

        String idPart = obs.getIdElement() != null ? obs.getIdElement().getIdPart() : null;
        if (idPart == null && obs.hasIdentifier()) {
            idPart = obs.getIdentifierFirstRep().getValue();
        }
        if (idPart == null) {
            throw new IllegalArgumentException("O recurso FHIR Observation deve conter um identificador válido.");
        }
        entity.setId(parseLongSafe(idPart));

        if (obs.hasSubject() && obs.getSubject().getReference() != null) {
            String patientRef = obs.getSubject().getReference().replace("Patient/", "").trim();
            entity.setIdPacienteFk(parseLongSafe(patientRef));
        }

        if (obs.hasStatus()) {
            entity.setStatusObservacao(obs.getStatus().toCode());
        }

        if (obs.hasCode() && !obs.getCode().getCoding().isEmpty()) {
            for (org.hl7.fhir.r4.model.Coding coding : obs.getCode().getCoding()) {
                if ("http://loinc.org".equalsIgnoreCase(coding.getSystem())) {
                    entity.setCodLoinc(coding.getCode());
                    if (coding.hasDisplay()) {
                        entity.setCodOriginal(coding.getDisplay());
                        entity.setDescricaoExame(coding.getDisplay());
                    }
                }
            }
            if (entity.getCodOriginal() == null && obs.getCode().hasText()) {
                entity.setCodOriginal(obs.getCode().getText());
                entity.setDescricaoExame(obs.getCode().getText());
            }
        }

        if (obs.hasValueQuantity()) {
            org.hl7.fhir.r4.model.Quantity qty = obs.getValueQuantity();
            if (qty.hasValue()) {
                entity.setValorResultado(qty.getValue());
            }
            if (qty.hasUnit()) {
                entity.setUnidadeMedida(qty.getUnit());
            }
        }

        if (obs.hasEffectiveDateTimeType()) {
            entity.setDataColeta(toLocalDateTime(obs.getEffectiveDateTimeType().getValue()));
        } else if (obs.hasIssued()) {
            entity.setDataColeta(toLocalDateTime(obs.getIssued()));
        }

        entity.setDataProcessamento(LocalDateTime.now());

        return entity;
    }
}

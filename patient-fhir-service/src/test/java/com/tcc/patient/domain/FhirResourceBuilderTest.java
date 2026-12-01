package com.tcc.patient.domain;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import org.hl7.fhir.r4.model.Coverage;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class FhirResourceBuilderTest {

    @Test
    void deveConverterDatasEpochDaysDoDebeziumCorretamente() {
        FhirResourceBuilder builder = new FhirResourceBuilder();
        long epochDay2020 = LocalDate.of(2020, 1, 1).toEpochDay(); // 18262
        long epochDay2030 = LocalDate.of(2030, 12, 31).toEpochDay(); // 22279

        String json = String.format(
            "{\"tb_beneficiario\":{\"CD_BENEFICIARIO\":1,\"CD_TITULO\":1000,\"ST_BENEFICIARIO\":\"A\",\"DT_INCLUSAO\":%d,\"DT_VALIDADE\":%d,\"CD_GRAU_PARENTESCO\":\"T\"}}",
            epochDay2020, epochDay2030
        );
        DocumentContext ctx = JsonPath.parse(json);

        Map<String, String> mapping = Map.of(
            "id", "$.tb_beneficiario.CD_BENEFICIARIO",
            "subscriberId", "$.tb_beneficiario.CD_TITULO",
            "titular", "$.tb_beneficiario.CD_TITULO",
            "status", "$.tb_beneficiario.ST_BENEFICIARIO",
            "periodStart", "$.tb_beneficiario.DT_INCLUSAO",
            "periodEnd", "$.tb_beneficiario.DT_VALIDADE",
            "dependent", "$.tb_beneficiario.CD_GRAU_PARENTESCO"
        );

        Coverage cov = builder.buildCoverage(ctx, mapping);
        assertNotNull(cov.getPeriod().getStart());
        assertNotNull(cov.getPeriod().getEnd());

        LocalDate start = cov.getPeriod().getStart().toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        LocalDate end = cov.getPeriod().getEnd().toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        assertEquals(LocalDate.of(2020, 1, 1), start);
        assertEquals(LocalDate.of(2030, 12, 31), end);
    }
}

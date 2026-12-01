package com.tcc.worker;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BenchmarkStatisticsTest {

    @Test
    @DisplayName("Deve calcular métricas estatísticas formais com precisão")
    void shouldCalculateStatisticsAccurately() {
        // Amostra de 5 dados controlados: [100, 200, 300, 400, 500]
        List<Long> latencias = List.of(100L, 200L, 300L, 400L, 500L);
        BenchmarkStatistics stats = BenchmarkStatistics.calculate(latencias, 5);

        assertEquals(5, stats.getTotalIterations());
        assertEquals(5, stats.getSuccessCount());
        assertEquals(0, stats.getFailureCount());
        assertEquals(100.0, stats.getSuccessRate());

        assertEquals(100L, stats.getMin());
        assertEquals(500L, stats.getMax());
        assertEquals(300.0, stats.getMean(), 0.001);

        // Desvio padrão amostral: sqrt(25000) ~ 158.113883
        assertEquals(158.114, stats.getStandardDeviation(), 0.001);

        // Percentis calculados com interpolação linear
        assertEquals(300.0, stats.getP50(), 0.001); // Mediana exata
        assertEquals(460.0, stats.getP90(), 0.001);
        assertEquals(480.0, stats.getP95(), 0.001);
        assertEquals(496.0, stats.getP99(), 0.001);

        // Jitter: diferenças consecutivas são todas |100|
        assertEquals(100.0, stats.getAverageJitter(), 0.001);
        assertEquals(100L, stats.getMaxJitter());
    }

    @Test
    @DisplayName("Deve tratar com segurança lista vazia")
    void shouldHandleEmptyListGracefully() {
        BenchmarkStatistics stats = BenchmarkStatistics.calculate(List.of(), 50);

        assertEquals(50, stats.getTotalIterations());
        assertEquals(0, stats.getSuccessCount());
        assertEquals(50, stats.getFailureCount());
        assertEquals(0.0, stats.getSuccessRate());
        assertEquals(0.0, stats.getMean());
        assertEquals(0.0, stats.getStandardDeviation());
    }

    @Test
    @DisplayName("Deve exportar resultados detalhados e sumário formal para CSV")
    void shouldExportResultsToCsv(@TempDir Path tempDir) throws IOException {
        File csvFile = tempDir.resolve("test_latency_results.csv").toFile();

        List<BenchmarkStatistics.IterationResult> results = new ArrayList<>();
        results.add(new BenchmarkStatistics.IterationResult(1, true, 320, 0, "2026-09-07T12:00:00Z"));
        results.add(new BenchmarkStatistics.IterationResult(2, true, 350, 30, "2026-09-07T12:00:01Z"));

        BenchmarkStatistics stats = BenchmarkStatistics.calculate(List.of(320L, 350L), 2);
        BenchmarkStatistics.exportToCsv(csvFile, results, stats);

        assertTrue(csvFile.exists());
        List<String> lines = Files.readAllLines(csvFile.toPath());
        assertFalse(lines.isEmpty());
        assertTrue(lines.get(0).contains("iteracao;status;latencia_ms;jitter_ms;timestamp"));
        assertTrue(lines.stream().anyMatch(l -> l.contains("p50_mediana")));
        assertTrue(lines.stream().anyMatch(l -> l.contains("desvio_padrao")));
        assertTrue(lines.stream().anyMatch(l -> l.contains("taxa_sucesso")));
    }
}

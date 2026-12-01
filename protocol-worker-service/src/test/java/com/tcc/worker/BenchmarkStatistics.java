package com.tcc.worker;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class BenchmarkStatistics {

    public record IterationResult(int iteration, boolean success, long latencyMs, long jitterMs, String timestamp) {}

    private final int totalIterations;
    private final int successCount;
    private final int failureCount;
    private final double successRate;
    private final long min;
    private final long max;
    private final double mean;
    private final double standardDeviation;
    private final double p50;
    private final double p90;
    private final double p95;
    private final double p99;
    private final double averageJitter;
    private final long maxJitter;

    public BenchmarkStatistics(int totalIterations, int successCount, int failureCount, double successRate,
                               long min, long max, double mean, double standardDeviation,
                               double p50, double p90, double p95, double p99,
                               double averageJitter, long maxJitter) {
        this.totalIterations = totalIterations;
        this.successCount = successCount;
        this.failureCount = failureCount;
        this.successRate = successRate;
        this.min = min;
        this.max = max;
        this.mean = mean;
        this.standardDeviation = standardDeviation;
        this.p50 = p50;
        this.p90 = p90;
        this.p95 = p95;
        this.p99 = p99;
        this.averageJitter = averageJitter;
        this.maxJitter = maxJitter;
    }

    public static BenchmarkStatistics calculate(List<Long> latencies, int totalIterations) {
        int successCount = latencies.size();
        int failureCount = totalIterations - successCount;
        double successRate = totalIterations > 0 ? ((double) successCount / totalIterations) * 100.0 : 0.0;

        if (latencies.isEmpty()) {
            return new BenchmarkStatistics(totalIterations, 0, failureCount, 0.0,
                    0, 0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0);
        }

        long min = Collections.min(latencies);
        long max = Collections.max(latencies);

        // Média aritmética
        double sum = 0.0;
        for (long val : latencies) {
            sum += val;
        }
        double mean = sum / successCount;

        // Desvio padrão amostral
        double varianceSum = 0.0;
        for (long val : latencies) {
            varianceSum += Math.pow(val - mean, 2);
        }
        double standardDeviation = successCount > 1 ? Math.sqrt(varianceSum / (successCount - 1)) : 0.0;

        // Percentis (p50, p90, p95, p99)
        List<Long> sorted = new ArrayList<>(latencies);
        Collections.sort(sorted);
        double p50 = calculatePercentile(sorted, 50.0);
        double p90 = calculatePercentile(sorted, 90.0);
        double p95 = calculatePercentile(sorted, 95.0);
        double p99 = calculatePercentile(sorted, 99.0);

        // Jitter (variação entre transações consecutivas na ordem de execução original)
        double jitterSum = 0.0;
        long maxJitter = 0;
        int jitterPairs = 0;
        for (int i = 1; i < latencies.size(); i++) {
            long diff = Math.abs(latencies.get(i) - latencies.get(i - 1));
            jitterSum += diff;
            if (diff > maxJitter) {
                maxJitter = diff;
            }
            jitterPairs++;
        }
        double averageJitter = jitterPairs > 0 ? jitterSum / jitterPairs : 0.0;

        return new BenchmarkStatistics(totalIterations, successCount, failureCount, successRate,
                min, max, mean, standardDeviation, p50, p90, p95, p99, averageJitter, maxJitter);
    }

    public static double calculatePercentile(List<Long> sortedData, double percentile) {
        if (sortedData == null || sortedData.isEmpty()) return 0.0;
        if (sortedData.size() == 1) return sortedData.get(0);

        double rank = (percentile / 100.0) * (sortedData.size() - 1);
        int lowerIndex = (int) Math.floor(rank);
        int upperIndex = (int) Math.ceil(rank);

        if (lowerIndex == upperIndex) {
            return sortedData.get(lowerIndex);
        }

        double weight = rank - lowerIndex;
        return sortedData.get(lowerIndex) * (1.0 - weight) + sortedData.get(upperIndex) * weight;
    }

    public static void exportToCsv(File file, List<IterationResult> results, BenchmarkStatistics stats) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file, StandardCharsets.UTF_8))) {
            // Seção 1: Dados brutos de cada iteração
            writer.write("iteracao;status;latencia_ms;jitter_ms;timestamp\n");
            for (IterationResult r : results) {
                writer.write(String.format(Locale.US, "%d;%s;%d;%d;%s\n",
                        r.iteration(),
                        r.success() ? "SUCESSO" : "TIMEOUT",
                        r.latencyMs(),
                        r.jitterMs(),
                        r.timestamp()));
            }

            // Seção 2: Métricas consolidadas formais para monografia / artigo
            writer.write("\nmetrica;valor_formatado;unidade\n");
            writer.write(String.format(Locale.US, "total_iteracoes;%d;qtd\n", stats.getTotalIterations()));
            writer.write(String.format(Locale.US, "sucessos;%d;qtd\n", stats.getSuccessCount()));
            writer.write(String.format(Locale.US, "falhas;%d;qtd\n", stats.getFailureCount()));
            writer.write(String.format(Locale.US, "taxa_sucesso;%.2f;%%\n", stats.getSuccessRate()));
            writer.write(String.format(Locale.US, "tempo_minimo;%d;ms\n", stats.getMin()));
            writer.write(String.format(Locale.US, "tempo_maximo;%d;ms\n", stats.getMax()));
            writer.write(String.format(Locale.US, "tempo_medio;%.2f;ms\n", stats.getMean()));
            writer.write(String.format(Locale.US, "desvio_padrao;%.2f;ms\n", stats.getStandardDeviation()));
            writer.write(String.format(Locale.US, "p50_mediana;%.2f;ms\n", stats.getP50()));
            writer.write(String.format(Locale.US, "p90;%.2f;ms\n", stats.getP90()));
            writer.write(String.format(Locale.US, "p95;%.2f;ms\n", stats.getP95()));
            writer.write(String.format(Locale.US, "p99;%.2f;ms\n", stats.getP99()));
            writer.write(String.format(Locale.US, "jitter_medio;%.2f;ms\n", stats.getAverageJitter()));
            writer.write(String.format(Locale.US, "jitter_maximo;%d;ms\n", stats.getMaxJitter()));
        }
    }

    public void printReport() {
        System.out.println("\n╔═══════════════════════════════════════════════════════════════════════╗");
        System.out.println("║            RELATÓRIO ESTATÍSTICO FORMAL DE LATÊNCIA (E2E)            ║");
        System.out.println("║                   Design Science Research - TCC II                    ║");
        System.out.println("╠═══════════════════════════════════════════════════════════════════════╣");
        System.out.printf(Locale.US, "║ Iterações Totais:           %-41d ║%n", totalIterations);
        System.out.printf(Locale.US, "║ Sucessos (Consistência):    %d/%d (%.2f%%)%-28s ║%n", successCount, totalIterations, successRate, "");
        System.out.println("╠───────────────────────────────────────────────────────────────────────╢");
        System.out.println("║ MÉTRICAS DE TENDÊNCIA CENTRAL E DISPERSÃO                             ║");
        System.out.printf(Locale.US, "║ • Tempo Mínimo:             %d ms%-38s ║%n", min, "");
        System.out.printf(Locale.US, "║ • Tempo Máximo:             %d ms%-38s ║%n", max, "");
        System.out.printf(Locale.US, "║ • Tempo Médio (μ):          %.2f ms%-35s ║%n", mean, "");
        System.out.printf(Locale.US, "║ • Desvio Padrão (σ):        %.2f ms%-35s ║%n", standardDeviation, "");
        System.out.println("╠───────────────────────────────────────────────────────────────────────╢");
        System.out.println("║ PERCENTIS DE LATÊNCIA DE CAUDA (SLA / QoS)                            ║");
        System.out.printf(Locale.US, "║ • p50 (Mediana):            %.2f ms%-35s ║%n", p50, "");
        System.out.printf(Locale.US, "║ • p90:                      %.2f ms%-35s ║%n", p90, "");
        System.out.printf(Locale.US, "║ • p95:                      %.2f ms%-35s ║%n", p95, "");
        System.out.printf(Locale.US, "║ • p99:                      %.2f ms%-35s ║%n", p99, "");
        System.out.println("╠───────────────────────────────────────────────────────────────────────╢");
        System.out.println("║ ESTABILIDADE E JITTER TEMPORAL                                        ║");
        System.out.printf(Locale.US, "║ • Jitter Médio:             %.2f ms%-35s ║%n", averageJitter, "");
        System.out.printf(Locale.US, "║ • Jitter Máximo:            %d ms%-38s ║%n", maxJitter, "");
        System.out.println("╚═══════════════════════════════════════════════════════════════════════╝");
    }

    public int getTotalIterations() { return totalIterations; }
    public int getSuccessCount() { return successCount; }
    public int getFailureCount() { return failureCount; }
    public double getSuccessRate() { return successRate; }
    public long getMin() { return min; }
    public long getMax() { return max; }
    public double getMean() { return mean; }
    public double getStandardDeviation() { return standardDeviation; }
    public double getP50() { return p50; }
    public double getP90() { return p90; }
    public double getP95() { return p95; }
    public double getP99() { return p99; }
    public double getAverageJitter() { return averageJitter; }
    public long getMaxJitter() { return maxJitter; }
}

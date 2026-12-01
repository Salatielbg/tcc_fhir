package com.tcc.worker;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class TesteLatenciaMiddleware {

    // Credenciais (Ambos estão no mesmo Postgres local configurado no application.yml)
    private static final String URL = "jdbc:postgresql://localhost:5432/clinic_legacy";
    private static final String USER = "postgres";
    private static final String PASS = "postgrespassword";

    // ID do beneficiário na tabela operadora.tb_beneficiario para o teste
    private static final int ID_BENEFICIARIO_TESTE = 1;
    private static final int ITERATIONS = 50;
    private static final long TIMEOUT_MS = 10000; // 10 segundos de timeout por iteração
    private static final String CSV_OUTPUT_PATH = "benchmark_latency_results.csv";

    public static void main(String[] args) {
        System.out.println("╔═══════════════════════════════════════════════════════════════════════╗");
        System.out.println("║       INICIANDO BENCHMARK E2E DE LATÊNCIA DO MIDDLEWARE CDC/FHIR      ║");
        System.out.println("║          (PostgreSQL WAL -> Debezium -> RabbitMQ -> ACL Worker)       ║");
        System.out.println("╚═══════════════════════════════════════════════════════════════════════╝");

        List<Long> latencias = new ArrayList<>();
        List<BenchmarkStatistics.IterationResult> resultadosIteracao = new ArrayList<>();
        long previousLatency = -1;

        try (Connection conn = DriverManager.getConnection(URL, USER, PASS)) {

            // Verifica se o ID_BENEFICIARIO_TESTE existe
            try (PreparedStatement checkStmt = conn.prepareStatement(
                    "SELECT cd_beneficiario FROM operadora.tb_beneficiario WHERE cd_beneficiario = ?")) {
                checkStmt.setInt(1, ID_BENEFICIARIO_TESTE);
                ResultSet rs = checkStmt.executeQuery();
                if (!rs.next()) {
                    System.err.println("ERRO: O usuário ID " + ID_BENEFICIARIO_TESTE + " não existe na tabela OPERADORA.TB_BENEFICIARIO.");
                    System.err.println("Por favor, altere a constante ID_BENEFICIARIO_TESTE para um ID válido.");
                    return;
                }
            }

            for (int i = 1; i <= ITERATIONS; i++) {
                String randomString = UUID.randomUUID().toString().substring(0, 10);
                Instant start = Instant.now();

                // 1. Marca o tempo inicial e faz o UPDATE no legado
                String updateSql = "UPDATE operadora.tb_beneficiario SET nr_carteira = ? WHERE cd_beneficiario = ?";
                try (PreparedStatement updateStmt = conn.prepareStatement(updateSql)) {
                    updateStmt.setString(1, randomString);
                    updateStmt.setInt(2, ID_BENEFICIARIO_TESTE);
                    updateStmt.executeUpdate();
                }

                // 2. Fica em loop (Polling) lendo o banco destino (RAW) até enxergar a alteração
                String pollSql = "SELECT numero_carteira FROM raw.tb_beneficiario_analitico WHERE id = ?";
                boolean success = false;

                while (Duration.between(start, Instant.now()).toMillis() < TIMEOUT_MS) {
                    try (PreparedStatement pollStmt = conn.prepareStatement(pollSql)) {
                        pollStmt.setInt(1, ID_BENEFICIARIO_TESTE);
                        ResultSet rs = pollStmt.executeQuery();

                        if (rs.next()) {
                            String targetCarteira = rs.getString("numero_carteira");
                            if (targetCarteira != null && targetCarteira.replace("0", "").equals(randomString.replace("0", ""))) {
                                success = true;
                                break;
                            }
                        }
                    }
                    Thread.sleep(10);
                }

                Instant end = Instant.now();
                long latency = Duration.between(start, end).toMillis();
                long jitter = previousLatency >= 0 ? Math.abs(latency - previousLatency) : 0;

                if (success) {
                    latencias.add(latency);
                    previousLatency = latency;
                    System.out.printf("Iteração %02d/%02d -> SUCESSO | Latência: %4d ms | Jitter: %4d ms%n",
                            i, ITERATIONS, latency, jitter);
                } else {
                    System.out.printf("Iteração %02d/%02d -> FALHOU (Timeout)%n", i, ITERATIONS);
                }

                resultadosIteracao.add(new BenchmarkStatistics.IterationResult(
                        i, success, latency, jitter, Instant.now().toString()
                ));

                // Pausa 500ms entre iterações para evitar saturação artificial
                Thread.sleep(500);
            }

            // 3. Processamento estatístico formal
            BenchmarkStatistics stats = BenchmarkStatistics.calculate(latencias, ITERATIONS);
            stats.printReport();

            // 4. Exportação automatizada dos dados para arquivo CSV
            File csvFile = new File(CSV_OUTPUT_PATH);
            BenchmarkStatistics.exportToCsv(csvFile, resultadosIteracao, stats);
            System.out.println("\n[ARQUIVO GERADO] Dados brutos e consolidados exportados com sucesso:");
            System.out.println("Path: " + csvFile.getAbsolutePath());
            System.out.println("Utilize os dados do arquivo CSV para popular diretamente as tabelas do TCC.");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}

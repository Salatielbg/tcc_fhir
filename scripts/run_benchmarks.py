import json
import math
import os
import re
import statistics
import subprocess
import threading
import time
import urllib.request
import base64
from pathlib import Path

SCRATCH = Path(r"C:\Users\Salatiel\.gemini\antigravity\brain\b6474bb1-70b0-4e43-8bf1-f06842b94ee3\scratch")
KTR_PATH = SCRATCH / "Baseline_TCC.ktr"
PAN_BAT = r"C:\Users\Salatiel\Downloads\data-integration\Pan.bat"
RESULTS_JSON = SCRATCH / "benchmark_results_v2.json"

RABBIT_AUTH = base64.b64encode(b"guest:guest").decode()

def run_psql(sql: str, fetch: bool = True) -> str:
    cmd = ["docker", "exec", "-i", "legacy-db", "psql", "-U", "postgres", "-d", "clinic_legacy", "-t", "-A", "-c", sql]
    res = subprocess.run(cmd, capture_output=True, text=True, check=True)
    return res.stdout.strip() if fetch else ""

def run_psql_file(sql: str) -> str:
    cmd = ["docker", "exec", "-i", "legacy-db", "psql", "-U", "postgres", "-d", "clinic_legacy", "-t", "-A"]
    res = subprocess.run(cmd, input=sql, capture_output=True, text=True, check=True)
    return res.stdout.strip()

def rabbit_api(path: str, method: str = "GET"):
    req = urllib.request.Request(f"http://localhost:15672/api{path}", method=method)
    req.add_header("Authorization", f"Basic {RABBIT_AUTH}")
    with urllib.request.urlopen(req, timeout=5) as resp:
        body = resp.read().decode("utf-8")
        return json.loads(body) if body else None

def purge_queues():
    queues = [
        "cdc.clinic_legacy.operadora.tb_beneficiario",
        "cdc.clinic_legacy.public.tb_paciente_cadastro",
        "cdc.clinic_legacy.public.t_exames_resultado",
        "fhir.protocolo.gerado",
        "patient-fhir-dlq",
        "fhir.protocolo.gerado.dlq",
        "fhir.rnds.despacho",
    ]
    for q in queues:
        try:
            rabbit_api(f"/queues/%2f/{q}/contents", method="DELETE")
        except Exception:
            pass

def get_queue_info(q: str):
    try:
        return rabbit_api(f"/queues/%2f/{q}")
    except Exception:
        return {}

def sample_docker_cpu(container: str = "legacy-db") -> float:
    try:
        out = subprocess.check_output(
            ["docker", "stats", "--no-stream", "--format", "{{.CPUPerc}}", container],
            text=True,
            timeout=5,
        ).strip().replace("%", "")
        return float(out)
    except Exception:
        return 0.0

def check_waiting_locks() -> int:
    sql = """
    SELECT count(*) FROM pg_stat_activity a
    JOIN pg_locks l ON a.pid = l.pid
    WHERE NOT l.granted
      AND a.datname = 'clinic_legacy';
    """
    try:
        return int(run_psql(sql))
    except Exception:
        return -1

def populate_50k_beneficiarios():
    sql = """
    TRUNCATE TABLE operadora.tb_beneficiario RESTART IDENTITY CASCADE;
    """
    run_psql(sql, fetch=False)
    # 50 batches of 1,000 rows in separate transactions
    batch_sql_parts = []
    for b in range(50):
        start_id = b * 1000 + 1
        end_id = (b + 1) * 1000
        batch_sql_parts.append(f"""
        INSERT INTO operadora.tb_beneficiario (
            cd_beneficiario, cd_pessoa, cd_titulo, cd_grau_parentesco,
            st_beneficiario, nr_carteira, dt_cancelamento, dt_inclusao, dt_validade
        )
        SELECT
            g,
            ((g - 1) % 5) + 1,
            CASE WHEN g % 2 = 1 THEN 1000 ELSE 2000 END,
            CASE WHEN g % 3 = 1 THEN 'T' ELSE 'D' END,
            CASE WHEN g % 10 = 0 THEN 'I' ELSE 'A' END,
            LPAD(g::text, 15, '0'),
            CASE WHEN g % 10 = 0 THEN DATE '2025-12-31' ELSE NULL END,
            DATE '2020-01-01',
            DATE '2030-12-31'
        FROM generate_series({start_id}, {end_id}) AS g;
        """)
    run_psql_file("\n".join(batch_sql_parts))

class PgbenchMonitor:
    def __init__(self, duration_s: int = 1200):
        self.duration_s = duration_s
        self.proc = None
        self.samples = []
        self.stop_flag = False
        self.thread = None

    def start(self):
        cmd = [
            "docker", "exec", "legacy-db",
            "pgbench", "-c", "8", "-j", "4", "-T", str(self.duration_s),
            "-P", "5", "-U", "postgres", "clinic_legacy"
        ]
        self.proc = subprocess.Popen(
            cmd, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, bufsize=1
        )
        self.thread = threading.Thread(target=self._reader, daemon=True)
        self.thread.start()

    def _reader(self):
        # progress: 5.0 s, 1234.5 tps, lat 6.480 ms stddev 3.210, 0 failed
        pat = re.compile(r"progress:\s+[\d.]+\s+s,\s+([\d.]+)\s+tps,\s+lat\s+([\d.]+)\s+ms")
        for line in self.proc.stdout:
            m = pat.search(line)
            if m:
                self.samples.append((float(m.group(1)), float(m.group(2))))
            if self.stop_flag:
                break

    def stop(self):
        self.stop_flag = True
        if self.proc and self.proc.poll() is None:
            subprocess.run(["docker", "exec", "legacy-db", "pkill", "-INT", "pgbench"], capture_output=True)
            try:
                self.proc.wait(timeout=5)
            except subprocess.TimeoutExpired:
                self.proc.kill()
        if self.thread:
            self.thread.join(timeout=2)
        tps_vals = [s[0] for s in self.samples]
        lat_vals = [s[1] for s in self.samples]
        return {
            "samples": len(self.samples),
            "tps_mean": round(statistics.mean(tps_vals), 2) if tps_vals else None,
            "tps_std": round(statistics.stdev(tps_vals), 2) if len(tps_vals) > 1 else 0.0,
            "lat_ms_mean": round(statistics.mean(lat_vals), 3) if lat_vals else None,
            "lat_ms_std": round(statistics.stdev(lat_vals), 3) if len(lat_vals) > 1 else 0.0,
        }

def setup_tables():
    sql = """
    CREATE TABLE IF NOT EXISTS raw.tb_beneficiario_etl (
        LIKE raw.tb_beneficiario_analitico INCLUDING ALL
    );
    """
    run_psql(sql, fetch=False)

def run_oltp_baseline():
    print("\n=== 1. OLTP BASELINE (pgbench isolado, 35s) ===")
    mon = PgbenchMonitor(duration_s=35)
    cpus = []
    mon.start()
    for _ in range(7):
        time.sleep(4)
        cpus.append(sample_docker_cpu("legacy-db"))
    time.sleep(8)
    stats = mon.stop()
    stats["db_cpu_mean"] = round(statistics.mean(cpus), 2)
    print("OLTP Baseline:", stats)
    return stats

def run_etl_benchmark(runs: int = 3):
    print(f"\n=== 2. ETL PENTAHO ({runs} repeticoes com pgbench concorrente) ===")
    subprocess.run(["docker", "stop", "patient-fhir-service", "protocol-worker-service"], capture_output=True)
    populate_50k_beneficiarios()
    cnt = int(run_psql("SELECT count(*) FROM operadora.tb_beneficiario;"))
    assert cnt == 50000, f"Expected 50000, got {cnt}"

    results = []
    for r in range(1, runs + 1):
        run_psql("TRUNCATE TABLE raw.tb_beneficiario_etl;", fetch=False)
        mon = PgbenchMonitor(duration_s=600)
        mon.start()
        time.sleep(2)

        locks_max = 0
        cpus = []
        done = threading.Event()

        def watcher():
            nonlocal locks_max
            while not done.is_set():
                lk = check_waiting_locks()
                if lk > locks_max:
                    locks_max = lk
                cpus.append(sample_docker_cpu("legacy-db"))
                time.sleep(2)

        w_thread = threading.Thread(target=watcher, daemon=True)
        w_thread.start()

        t0 = time.perf_counter()
        proc = subprocess.run(
            [PAN_BAT, f"/file:{KTR_PATH}", "/level:Basic"],
            capture_output=True, text=True, errors="replace"
        )
        t1 = time.perf_counter()
        done.set()
        w_thread.join(timeout=2)
        oltp = mon.stop()

        elapsed = round(t1 - t0, 2)
        dest_cnt = int(run_psql("SELECT count(*) FROM raw.tb_beneficiario_etl;"))
        rate = round(dest_cnt / elapsed, 2)
        rec = {
            "run": r,
            "exit_code": proc.returncode,
            "elapsed_s": elapsed,
            "rows": dest_cnt,
            "throughput_reg_s": rate,
            "waiting_locks_max": locks_max,
            "db_cpu_mean": round(statistics.mean(cpus), 2) if cpus else 0.0,
            "oltp": oltp,
        }
        print(f"ETL Run {r}:", rec)
        results.append(rec)
    return results

def run_middleware_benchmark(runs: int = 3):
    print(f"\n=== 3. MIDDLEWARE CDC+FHIR ({runs} repeticoes com pgbench concorrente) ===")
    subprocess.run(["docker", "start", "patient-fhir-service", "protocol-worker-service"], capture_output=True)
    time.sleep(15)
    results = []
    for r in range(1, runs + 1):
        run_psql("TRUNCATE TABLE operadora.tb_beneficiario RESTART IDENTITY CASCADE;", fetch=False)
        # Drain any in-flight WAL/RabbitMQ backlog until queues and destination stabilize
        for _ in range(15):
            purge_queues()
            time.sleep(2)
            q_cdc = get_queue_info("cdc.clinic_legacy.operadora.tb_beneficiario").get("messages", 0)
            q_fhir = get_queue_info("fhir.protocolo.gerado").get("messages", 0)
            if q_cdc == 0 and q_fhir == 0:
                break
        run_psql("TRUNCATE TABLE raw.tb_beneficiario_analitico;", fetch=False)
        time.sleep(2)

        mon = PgbenchMonitor(duration_s=1800)
        mon.start()
        time.sleep(2)

        locks_max = 0
        peak_rate = 0.0
        cpus = []

        t0 = time.perf_counter()
        populate_50k_beneficiarios()
        t_insert_done = time.perf_counter()
        print(f"Run {r}: 50.000 INSERTs (50 lotes x 1000) concluidos em {t_insert_done - t0:.2f}s. Aguardando consumo total...")

        while True:
            dest_cnt = int(run_psql("SELECT count(*) FROM raw.tb_beneficiario_analitico;"))
            q_info = get_queue_info("fhir.protocolo.gerado")
            rate = q_info.get("message_stats", {}).get("ack_details", {}).get("rate", 0.0)
            if rate > peak_rate:
                peak_rate = rate
            lk = check_waiting_locks()
            if lk > locks_max:
                locks_max = lk
            cpus.append(sample_docker_cpu("legacy-db"))
            if dest_cnt >= 50000:
                break
            if time.perf_counter() - t0 > 1200:
                print("TIMEOUT!")
                break
            time.sleep(1.0)

        t1 = time.perf_counter()
        oltp = mon.stop()
        elapsed = round(t1 - t0, 2)
        dlq1 = get_queue_info("patient-fhir-dlq").get("messages", -1)
        dlq2 = get_queue_info("fhir.protocolo.gerado.dlq").get("messages", -1)

        rec = {
            "run": r,
            "elapsed_s": elapsed,
            "insert_phase_s": round(t_insert_done - t0, 2),
            "rows": dest_cnt,
            "throughput_msg_s": round(dest_cnt / elapsed, 2),
            "peak_consume_rate_msg_s": round(peak_rate, 2),
            "waiting_locks_max": locks_max,
            "dlq_patient": dlq1,
            "dlq_fhir": dlq2,
            "db_cpu_mean": round(statistics.mean(cpus), 2) if cpus else 0.0,
            "oltp": oltp,
        }
        print(f"Middleware Run {r}:", rec)
        results.append(rec)
    return results

def verify_data_equality():
    print("\n=== 4. VERIFICACAO DE IGUALDADE E INTEGRIDADE (ETL vs MIDDLEWARE) ===")
    sql = """
    WITH etl AS (
        SELECT id, grupo, pessoa, contrato, numero_carteira, titular,
               data_inicio_cobertura, ativo, data_validade, data_exclusao, grau_dependencia
        FROM raw.tb_beneficiario_etl
    ),
    mw AS (
        SELECT id, grupo, pessoa, contrato, numero_carteira, titular,
               data_inicio_cobertura, ativo, data_validade, data_exclusao, grau_dependencia
        FROM raw.tb_beneficiario_analitico
    ),
    diff1 AS (SELECT * FROM etl EXCEPT SELECT * FROM mw),
    diff2 AS (SELECT * FROM mw EXCEPT SELECT * FROM etl)
    SELECT
        (SELECT count(*) FROM etl) AS cnt_etl,
        (SELECT count(*) FROM mw) AS cnt_mw,
        (SELECT count(*) FROM diff1) AS only_in_etl,
        (SELECT count(*) FROM diff2) AS only_in_mw,
        (SELECT md5(string_agg(concat_ws('|', id, grupo, pessoa, contrato, numero_carteira, titular, data_inicio_cobertura, ativo, data_validade, COALESCE(data_exclusao::text,'NULL'), grau_dependencia), E'\\n' ORDER BY id)) FROM etl) AS md5_etl,
        (SELECT md5(string_agg(concat_ws('|', id, grupo, pessoa, contrato, numero_carteira, titular, data_inicio_cobertura, ativo, data_validade, COALESCE(data_exclusao::text,'NULL'), grau_dependencia), E'\\n' ORDER BY id)) FROM mw) AS md5_mw;
    """
    out = run_psql(sql)
    parts = out.split("|")
    res = {
        "cnt_etl": int(parts[0]),
        "cnt_mw": int(parts[1]),
        "only_in_etl": int(parts[2]),
        "only_in_mw": int(parts[3]),
        "md5_etl": parts[4],
        "md5_mw": parts[5],
        "exact_match": (parts[0] == parts[1] == "50000" and parts[2] == "0" and parts[3] == "0" and parts[4] == parts[5]),
    }
    print("Data Equality:", res)
    return res

if __name__ == "__main__":
    setup_tables()
    summary = {
        "oltp_baseline": run_oltp_baseline(),
        "etl_runs": run_etl_benchmark(runs=3),
        "middleware_runs": run_middleware_benchmark(runs=3),
        "data_equality": verify_data_equality(),
    }
    RESULTS_JSON.write_text(json.dumps(summary, indent=2), encoding="utf-8")
    print(f"\nSaved results to {RESULTS_JSON}")

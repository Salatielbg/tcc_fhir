# 🏥 Middleware Orientado a Eventos para Interoperabilidade em Saúde (CDC → HL7 FHIR R4)

> **Proposta e Avaliação Experimental de uma Arquitetura Orientada a Eventos com CDC e HL7 FHIR R4 para Modernização de Fluxos ETL em Saúde**  
> Trabalho de Conclusão de Curso (TCC II — UNEMAT, Campus Universitário de Sinop, 2026), alinhado às diretrizes da **Rede Nacional de Dados em Saúde (RNDS)** (instituída pela Portaria MS nº 1.434/2020 e cuja documentação técnica adota o **HL7 FHIR** como referência de interoperabilidade semântica).  
> **Orientador:** Prof. Me. Francisco Sanches Banhos Filho

---

## 🎯 Problema & Motivação

Integrações legadas baseadas em **ETL em lote (*batch*)** impõem gargalos críticos em sistemas de saúde:
- **Defasagem temporal (D+1):** dados assistenciais e cadastrais só sincronizam em janelas periódicas;
- **Competição por recursos na origem:** varreduras extensivas (*Full Table Scans*), *views* e *stored procedures* disputam CPU, I/O e *buffer pool* com o sistema transacional OLTP;
- **Acoplamento estrutural:** ausência de um modelo semântico canônico entre sistemas heterogêneos e dificuldade na captura de exclusões físicas.

---

## 🏗️ Arquitetura e Padrões Aplicados

O middleware foi projetado sob o paradigma da **Design Science Research (DSR)** combinando **Arquitetura Orientada a Eventos (EDA)**, **Padrão Estrangulador (*Strangler Fig*)** para migração incremental, **Arquitetura Hexagonal** e **Camada Anticorrupção (ACL)**:

```mermaid
flowchart LR
    DB[("PostgreSQL 15 (:5432)<br/>clinic_legacy (WAL)")] -->|"pgoutput · Captura Passiva"| DEB["Debezium Server 2.4<br/>(debezium-cdc)"]

    DEB --> Q1["Fila CDC Beneficiários<br/>operadora.tb_beneficiario"]
    DEB --> Q2["Fila CDC Exames<br/>public.t_exames_resultado"]

    Q1 -->|"AMQP"| PAT["patient-fhir-service (:8081)<br/>Enriquecimento PK + Caffeine<br/>Bundle Patient + Coverage"]
    Q2 -->|"AMQP"| OBS["observation-fhir-service (:8082)<br/>Normalização LOINC<br/>Resource Observation"]

    PAT -->|"fhir.protocolo.gerado"| EX(("RabbitMQ 3<br/>Topic Exchange + DLQ"))
    OBS -->|"fhir.observation.gerado"| EX

    EX -->|"ACL"| WRK["protocol-worker-service (:8085)<br/>Flattening + Soft-Delete"]
    EX -->|"Fan-Out"| RNDS["Barramento RNDS<br/>(FhirRndsDispatcherListener)"]

    WRK -->|"UPSERT Idempotente"| RAW[("Banco Analítico<br/>Schema RAW")]
```

> **API Gateway (`gateway-service :8080`):** fachada reativa HTTP/REST (Spring Cloud Gateway) que roteia `/paciente/**` e `/patient/**` → `:8081`, `/exame/**` e `/observation/**` → `:8082`, e `/worker/**` → `:8085`.

### Destaques de Engenharia
- **Processamento *Schemaless* (`patient-fhir-service`):** manipulação dinâmica de eventos (`Map<String, Object>`) com extração via **Jayway JsonPath** externalizada em configuração (`fhir-mapping.yml`).
- **Motor de Enriquecimento Dinâmico (*Control Plane vs. Data Plane*):** regras SQL armazenadas em `middleware.tb_enrichment_rules` e mantidas em memória com **Caffeine Cache** (`@Cacheable`), buscando dados satélites pontualmente por chave primária sem varreduras de tabela.
- **Multi-tenancy Dinâmico (`TenantResolver`):** resolução do inquilino diretamente dos cabeçalhos AMQP e payload CDC sem recompilação.
- **Sincronização de Expurgo / *Soft-Delete*:** mutações de exclusão física na origem (`op = 'd'`) são capturadas via *before image* do WAL, convertidas em cancelamento de vigência no recurso FHIR `Coverage` e persistidas como inativação lógica rastreável (`ATIVO = false`).
- **Tolerância a Falhas & Idempotência (`protocol-worker-service`):** Camada Anticorrupção (ACL) com *flattening* de Bundles FHIR, persistência idempotente (**UPSERT** via Spring Data JPA), isolamento de mensagens corrompidas em **Dead Letter Queues (DLQ)** (`patient-fhir-dlq`, `fhir.protocolo.gerado.dlq`, `observation-fhir-dlq`) com `default-requeue-rejected: false` e *fan-out* plugável para a RNDS.
- **Domínio Clínico (`observation-fhir-service`):** normalização de resultados de exames laboratoriais para a ontologia internacional **LOINC** e emissão de recursos **HL7 FHIR R4 `Observation`**.

---

## ⚙️ Stack Tecnológica

- **Linguagem & Framework:** Java 17, Spring Boot 3.2.3, Spring Cloud Gateway, Spring Data JPA, Spring AMQP
- **Interoperabilidade:** HAPI FHIR R4 Core v6.10.0 (`Patient`, `Coverage`, `Observation`, `Bundle`), Ontologia LOINC
- **CDC & Mensageria:** Debezium Server 2.4 (`pgoutput`), RabbitMQ 3 (`rabbitmq:3-management`, Topic Exchanges, DLQ)
- **Banco, Cache & Parse:** PostgreSQL 15 (`wal_level = logical`), Caffeine Cache, Jayway JsonPath
- **Infraestrutura & Baseline:** Docker, Docker Compose, OpenAPI/Swagger, JUnit 5, Mockito, Pentaho Data Integration (`scripts/Baseline_TCC.ktr`)

---

## 📊 Resultados Experimentais (TCC II)

A validação comparativa entre o ETL legado (`scripts/Baseline_TCC.ktr`) e o middleware proposto (com dados sintéticos em ambiente conteinerizado sob carga OLTP concorrente) demonstrou:

### 1. Decomposição da Latência Ponta a Ponta (E2E) — 50 eventos pareados
| Etapa do Pipeline | Média ($\mu$) | Desvio ($\sigma$) | Participação |
| :--- | :---: | :---: | :---: |
| **1. Captura WAL + Debezium + Fila CDC (+ polling 10 ms)** | 516,66 ms | 92,80 ms | **98,2%** |
| **2. Produtor `patient-fhir-service` (enriquecimento + FHIR)** | 1,64 ms | 4,03 ms | 0,3% |
| **3. Trânsito no broker RabbitMQ (`fhir.protocolo.gerado`)** | 1,32 ms | 0,91 ms | 0,3% |
| **4. Consumidor ACL `protocol-worker-service` (flattening + UPSERT)** | 6,40 ms | 2,60 ms | 1,2% |
| **Total Ponta a Ponta (E2E)** | **526,02 ms** | **93,81 ms** | **100%** |

### 2. Igualdade de Dados e Resiliência (50.000 registros)
- **Igualdade Determinística (11/11 colunas):** `only_in_etl = 0`, `only_in_mw = 0` e checksum idêntico (`MD5 = 280f9fecf25ac6f53c3ee10d63cba081`) entre `RAW.TB_BENEFICIARIO_ETL` e `RAW.TB_BENEFICIARIO_ANALITICO`.
- **Resiliência (DLQ):** **0** mensagens rejeitadas (`patient-fhir-dlq = 0`, `fhir.protocolo.gerado.dlq = 0`).
- **Captura não intrusiva:** leitura passiva e assíncrona do WAL, eliminando varreduras SQL periódicas sobre as tabelas de domínio.

---

## 🚀 Como Executar

### 1. Pré-requisitos
- Docker e Docker Compose
- Java 17+ e Maven 3.8+ (para execução local de testes)

### 2. Subir a infraestrutura base (PostgreSQL, RabbitMQ e Debezium)

> **Observação:** aguarde o `rabbitmq-broker` inicializar antes do `debezium-cdc` (caso o Debezium inicie antes do broker aceitar conexões AMQP, execute `docker start debezium-cdc`).

```bash
docker compose -f docker-compose.yml up -d
```

- **PostgreSQL:** `localhost:5432` (banco `clinic_legacy`, usuário `postgres`, senha `postgrespassword`)
- **RabbitMQ Management:** `http://localhost:15672` (`guest` / `guest`)

### 3. Subir os microsserviços

```bash
docker compose -f docker-compose.apps.yml up -d --build
```

- **API Gateway:** `http://localhost:8080`
- **Swagger / OpenAPI (`patient-fhir-service`):** `http://localhost:8081/swagger-ui.html`

### 4. Testes Unitários

```bash
mvn test
```

---

## 📁 Estrutura de Pastas

```text
├── database/                  # DDLs sintéticos, regras de enriquecimento e config Debezium
├── docs/                      # Relatórios técnicos e guias de infraestrutura
├── gateway-service/           # API Gateway (Spring Cloud Gateway)
├── observation-fhir-service/  # Microsserviço FHIR R4 Observation (LOINC)
├── patient-fhir-service/      # Microsserviço FHIR R4 Patient + Coverage (Hexagonal)
├── protocol-worker-service/   # Consumidor ACL, persistência RAW e fan-out RNDS
├── scripts/                   # Pipeline baseline PDI (.ktr) e scripts de benchmark E2E
├── docker-compose.yml         # Infraestrutura: PostgreSQL 15, RabbitMQ e Debezium
├── docker-compose.apps.yml    # Build e execução dos microsserviços
└── pom.xml                    # Parent POM Maven
```

---

## 📫 Autor

**Salatiel Bonfim Gomes** — Desenvolvedor Full Stack (Java · Spring Boot · Angular)  
💼 [LinkedIn](https://www.linkedin.com/in/salatiel-bonfim/) · 📧 salatielbonfim236@gmail.com

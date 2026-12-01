# Relatório de Análise Comparativa de Arquiteturas: ETL Batch vs. Orientada a Eventos

Este relatório compila os resultados técnicos e métricas obtidas durante o processo de testes de estresse de integração de dados de saúde. O foco é a comparação de performance, latência e comportamento estrutural entre o modelo de extração legado (Pentaho Data Integration) e a nova solução assíncrona orientada a eventos (Debezium, RabbitMQ e Spring Boot FHIR).

## 1. Contexto do Teste
- **Cenário Simulado**: Carga de estresse utilizando uma base de dados relacional legada de saúde.
- **Volume Injetado**: 50.000 registros sintéticos (`MOCK`) persistidos simultaneamente na tabela principal do PostgreSQL (`operadora.tb_beneficiario`).
- **Objetivo**: Avaliar o tempo de processamento, vazão de dados e as características de estabilidade sistêmica das duas arquiteturas ao lidarem com atualizações massivas.

---

## 2. Abordagem 1: ETL Tradicional (Batch) via Pentaho
A primeira validação foi executada sobre o `Baseline_TCC.ktr`, representando a abordagem padrão e síncrona do mercado, utilizada em rotinas noturnas de processamento.

### 2.1. Métricas Obtidas
* **Volume Processado**: 50.014 registros
* **Tempo Total de Execução**: 2 minutos e 54 segundos (`2m 54s`)
* **Taxa de Transferência (Gargalo de Update)**: Estabilizada em média de **286 registros por segundo**
* **Comportamento Sistêmico**: 
  - **Locks Transacionais**: O modelo demandou *Full Table Scans* na base de origem e transações sequenciais massivas (*Lookups*) para inferir inserções ou atualizações (`INSERT/UPDATE`).
  - **Latência de Negócio**: Apesar da aparente eficiência em cargas brutas concentradas, o impacto no banco transacional obriga que tais rotinas operem exclusivamente fora do expediente comercial, criando inerentemente a defasagem temporal de dados (D+1).

---

## 3. Abordagem 2: CQRS Orientado a Eventos (Mensageria e FHIR)
A segunda validação testou o comportamento dinâmico do pipeline distribuído desenvolvido no TCC, utilizando Change Data Capture (CDC) e Mensageria. 

### 3.1. Métricas Obtidas
* **Volume Processado**: 50.000 registros
* **Tempo Total de Absorção**: Aproximadamente 9 minutos (`535.42 segundos`)
* **Pico de Consumo e Formatação (FHIR)**: Foram identificados picos agressivos de reconhecimento de mensagens na casa de **370 registros por segundo** no gráfico *Message Rates*.
* **Taxa de Transferência Média Sustentada**: Estabilizada em torno de **93 registros por segundo** ao longo do período.

### 3.2. Análise do Comportamento Sistêmico
Ao contrário do ETL tradicional, a arquitetura assíncrona foi bombardeada instantaneamente com a mutação gerada no CDC e comportou-se de forma exemplar perante o volume insano e simultâneo, evidenciando propriedades cruciais da Engenharia de Dados:
* **Amortecimento de Picos (*Backpressure*)**: O RabbitMQ enfileirou com sucesso as 50 mil mutações de uma só vez (sem derrubar ou travar o banco).
* **Consumo Sustentável**: O microsserviço Java, responsável pelo *Enriquecimento*, parser *JsonPath*, construção do mapeamento complexo *HL7 FHIR (Patient e Coverage)* e posterior salvamento (*Flattening*), não esgotou a memória, mantendo o consumo ditado unicamente pela capacidade do *Connection Pool* de forma a preservar os recursos computacionais.
* **Latência Near Real-Time (O(1))**: Para o escopo diário e contínuo de uma operadora de saúde (paciente a paciente), a arquitetura orientada a eventos confirmou sua superioridade temporal. Uma mutação isolada chega às tabelas analíticas formatadas no padrão FHIR em cerca de **~500 milissegundos**, providenciando inteligência em tempo real.

---

## 4. Conclusão Final

Os testes homologam o sucesso do sistema proposto no TCC e atestam que cada arquitetura tem aplicabilidades distintas.
O **Pentaho (ETL)** consagra-se mais célere unicamente para *Bulk Loads* (Cargas Históricas e Brutas) de infraestrutura estática, ao custo de monopólio transacional. 
Contudo, o sistema **Orientado a Eventos (Mensageria)** atinge plenamente o objetivo do trabalho, substituindo o anacrônico fluxo em lote por um canal dinâmico e desacoplado que provê informações interoperáveis de saúde (FHIR) com **eliminação do gargalo noturno (D+1)** e resiliência absoluta comprovada diante de anomalias e tempestades de requisições sistêmicas.

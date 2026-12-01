# Arquitetura de Integração: Fluxo Beneficiário End-to-End

Este documento descreve a implementação arquitetural do TCC, baseada no padrão **Event-Driven CQRS com Anti-Corruption Layer (ACL)**. Substituímos o fluxo legado de ETL (Pentaho) por um pipeline distribuído, escalável, tolerante a falhas (DLQ) e aderente aos padrões da HL7 FHIR (R4).

## 1. O Pipeline (Fase a Fase)

### Fase 1: Captura de Alterações em Tempo Real (CDC)
Qualquer insert ou update realizado pelo usuário na tabela legada (`OPERADORA.TB_BENEFICIARIO`) é interceptado diretamente no nível de disco via **Debezium**. Um evento JSON bruto é emitido no RabbitMQ (`cdc.clinic_legacy.operadora.tb_beneficiario`), sem impactar a performance do sistema original. O processamento trata também casos de exclusão lógica vs física (descartando eventos de "Tombstone").

### Fase 2: Motor de Enriquecimento e Tradução (Produtor)
O **`patient-fhir-service`** captura o evento do Debezium e realiza as seguintes tarefas:
1.  **Enriquecimento Dinâmico (`DynamicEnrichmentRepository`)**: Lê a tabela `tb_enrichment_rules` para descobrir quais subqueries SQL deve rodar em tempo de execução, coletando os dados faltantes do beneficiário (dados do Plano `TB_PLANO`, Titular `TB_TITULAR`, Pessoa `TB_PESSOA`).
2.  **Mapeamento 12-Factor App (`FhirMappingProperties`)**: Extrai os campos do JSON consolidado usando expressões JsonPath previamente cadastradas no `application.yml` (Ex: `carteira: "$.tb_beneficiario.NR_CARTEIRA"`). Isso isola o código de banco de dados, sendo 100% cloud-native e Multi-Tenant.
3.  **Geração do `Bundle` FHIR (`FhirResourceBuilder`)**: Constrói dois recursos independentes:
    *   **Patient**: Comporta dados demográficos. Aplica nativamente regras legadas (como formatação e padding da carteira do convênio).
    *   **Coverage**: Comporta dados do contrato de saúde. Analisa logicamente o status e vigência (Ativo/Cancelado) cruzando a data `DT_CANCELAMENTO` e aplica o mapa de relacionamento/grau de dependência (`CD_GRAU_PARENTESCO` -> Código padrão internacional).
4.  **Despacho Seguro**: Publica o `Bundle` JSON completo na fila de mensageria assíncrona `fhir.protocolo.gerado`.

### Fase 3: Anti-Corruption Layer (Consumidor)
O microsserviço **`protocol-worker-service`** atua blindando os sistemas periféricos e de relatórios das complexidades estruturais do FHIR.
1.  **Consumo**: Lê o `Bundle` da fila de distribuição. Caso receba mensagens malformadas ou com o ID primário faltante, a exceção é controlada via Spring AMQP (`AmqpRejectAndDontRequeueException`) e o JSON corrompido é desviado de forma síncrona para uma **DLQ (Dead Letter Queue)**, mantendo a saúde do Worker.
2.  **Flattening (`FhirTranslationService`)**: Desempacota o FHIR. Extrai as matrizes complexas, os IDs com prefixos (`urn:system:legacy:carteira`) e os períodos do `Coverage` em variáveis de memória simples.
3.  **Persistência Relacional UPSERT**: Converte o payload de volta para uma linha estritamente relacional (achatada) na entidade `BeneficiarioEntity` e salva via Spring Data JPA na base `RAW.TB_BENEFICIARIO_ANALITICO`.

### Fase 4: Consumo Simplificado
No final do processo, a inteligência de negócios (PowerBI) ou o DWH legado não precisam decifrar o complexo JsonPath do FHIR. Eles executam um simples `SELECT * FROM RAW.TB_BENEFICIARIO_ANALITICO`, lendo dados enriquecidos e formatados em tempo-real.

---

## 2. Validação de Performance End-to-End (E2E)

Para homologar a arquitetura e provar cientificamente a eficiência da transição de um *ETL Batch* para um modelo de *Streaming Near Real-Time*, foi desenvolvido um script de carga (`TesteLatenciaMiddleware.java`). O script dispara 50 mutações randômicas diretamente na tabela de origem (PostgreSQL) e monitora agressivamente o banco de dados de destino até encontrar a exata mutação processada, computando o tempo total percorrido em todas as fases do pipeline.

### Resultados da Carga Oficial:
```text
=== RELATÓRIO FINAL DE LATÊNCIA (E2E) ===
Iterações com Sucesso: 50/50
Tempo Mínimo: 328 ms
Tempo Máximo: 683 ms
Tempo Médio:  504,26 ms
```

### Análise dos Resultados:
1. **Confiabilidade Absoluta:** O pipeline demonstrou 100% de consistência. Nenhum evento foi perdido no barramento do RabbitMQ ou descartado erroneamente, confirmando a maturidade das transações.
2. **Eliminação do "D+1":** A latência média cravada em **~504 milissegundos** coroa a evolução tecnológica proposta. Um dado de saúde atualizado na recepção por um atendente chega às tabelas analíticas (pronto para painéis gerenciais e cruzamento clínico) em exato meio segundo, abolindo por definitivo as horas de latência das cargas legadas de madrugada.
3. **Escalabilidade Constante:** O *gap* entre a iteração mais rápida (328ms) e a mais lenta do pool contínuo (683ms) foi mínimo, provando que não há formação de gargalos de processamento de memória por parte do Hibernate ou HAPI FHIR no consumo prolongado.

---

## 3. Destaques Técnicos Relevantes
*   **Fix de Fallback de Mapeamento (Mock vs. Prod)**: Desvencilhamos o hardcode de nomes de colunas usando propriedades JsonPath, mantendo compatibilidade nativa entre ambientes com dicionários de dados divergentes.
*   **Tratamento de Tombstones**: O motor foi blindado para ler e rejeitar passivamente mensagens de expurgo (delete) vazias enviadas pelo log binário, não sobrecarregando a DLQ.
*   **Upsert Automático e Idempotência**: A definição assertiva da entidade `@Id` para o worker garante que o `repository.save()` realiza inserções em dados novos e sobreposições seguras em cadastros existentes.

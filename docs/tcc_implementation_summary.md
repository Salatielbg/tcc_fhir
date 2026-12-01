# Resumo de Implementação do Artefato (DSR) - Integração de Dados de Saúde CDC-to-FHIR

Este documento resume a implementação técnica do artefato de software desenvolvido para o TCC, validando a migração de um fluxo de integração legado via ETL noturno para um middleware orientado a eventos (CDC), traduzindo dados heterogêneos para o padrão de interoperabilidade HL7 FHIR (R4).

## 1. Arquitetura e Infraestrutura Base
A fundação do projeto foi estabelecida sobre uma arquitetura orientada a eventos, executada localmente via Docker Compose:

*   **Banco de Dados Legado (PostgreSQL):** Criado o banco `clinic_legacy` com o schema `OPERADORA` para simular o modelo relacional fragmentado do cliente. Foram implementadas as tabelas `TB_BENEFICIARIO` (Plano do Usuário), `TB_PESSOA` (Dados Demográficos) e `TB_TITULAR` (Dados do Titular).
*   **Change Data Capture (Debezium):** Configurado para escutar o *Write-Ahead Log* (WAL) do Postgres usando o plugin `pgoutput`. O conector monitora dinamicamente a tabela raiz de cadastro (`operadora.tb_beneficiario`) em tempo real.
*   **Mensageria (RabbitMQ):** Atua como o *Message Broker*, recebendo os eventos JSON brutos do Debezium na exchange `cdc.exchange` com a *routing key* `cdc.events`, e os distribuindo (Fanout/Topic) para as filas específicas de cada microsserviço especialista (ex: `cdc.clinic_legacy.operadora.tb_beneficiario`).

## 2. Refatoração do Motor de Enriquecimento (Control Plane vs Data Plane)
Um dos principais desafios de integração na saúde é o acoplamento de *deploy*. Para evitar a necessidade de recompilar e dar *restart* na aplicação a cada novo cliente ou mapeamento, a abordagem de arquivos `YAML` estáticos foi substituída por um motor dinâmico (*Database-Driven*).

*   **Control Plane (Regras Dinâmicas):** Criada a tabela `tb_enrichment_rules` no schema `middleware`. Ela armazena metadados de como o microsserviço deve buscar dados satélites. As regras definem o caminho (*JsonPath*) da chave estrangeira no evento CDC e a query SQL bruta para buscar no banco legado.
*   **Cache em Memória (Caffeine):** Implementado o `EnrichmentRuleCacheService` com a anotação `@Cacheable`. O motor carrega as regras do banco de dados na inicialização e as mantém em cache de alta performance, reduzindo o *overhead* no banco.
*   **Data Plane (Enriquecimento no Voo):** O `DynamicEnrichmentRepository` processa os eventos do RabbitMQ. Ele utiliza `Jayway JsonPath` para ler a chave estrangeira direto da mensagem crua do Debezium, executa a SQL da regra em cache, e anexa os dados satélites (ex: Nome do Paciente, Dados do Titular) no payload em tempo de execução.

## 3. Tradução Semântica e HL7 FHIR R4
A regra arquitetural estabelecida ditava: **"Proibido o uso de DTOs Rígidos na Entrada"**.

*   **Abordagem Schemaless:** O payload enriquecido é manipulado internamente como `Map<String, Object>`, permitindo extrema flexibilidade perante as variações dos bancos de dados locais.
*   **Mapeamento Dinâmico:** As propriedades de mapeamento extraem valores do JSON em memória (com suporte a conversão de timestamps UNIX para Datas) para alimentar o construtor do Domínio.
*   **Integração HAPI FHIR:** O `FhirResourceBuilder` foi construído seguindo os padrões R4 da HL7. Ele processa o mapa de dados dinâmicos e instância objetos nativos do HAPI FHIR (Recursos `Patient` e `Coverage`), aplicando validações estruturais semânticas (ex: tradução de `CD_GRAU_PARENTESCO` para o `Relationship` correspondente, formatação de Identificadores).

## 4. Validação Fim a Fim (End-to-End)
A prova de conceito foi validada com sucesso simulando o cenário real de uma clínica:

1.  **Gatilho (Mutação):** Execução de um comando `INSERT/UPDATE` na tabela `OPERADORA.TB_BENEFICIARIO` do banco legado.
2.  **Captura (Streaming):** O Debezium interceptou a mudança no nível do disco (WAL) instantaneamente e roteou o evento JSON para o RabbitMQ sem bloquear a transação original.
3.  **Processamento (Patient-FHIR-Service):**
    *   O Listener `@RabbitListener` interceptou a mensagem (tanto eventos de leitura inicial `op: r`, quanto de criação `op: c` e edição `op: u`).
    *   O motor buscou os dados faltantes (TB_PESSOA) através das queries dinâmicas configuradas para o Tenant.
    *   Os objetos `Patient` e `Coverage` foram gerados utilizando a biblioteca HAPI FHIR.
    *   Os Recursos FHIR foram renderizados e logados com sucesso no console, concluindo o ciclo de transformação.

## 5. Próximos Passos Sugeridos
*   Implementação do `observation-fhir-service` (Resultados de Exames).
*   Configuração das rotas do API Gateway.
*   Testes de Performance / Carga no Broker de Mensagens.

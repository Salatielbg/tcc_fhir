Atue como um Arquiteto de Software Sénior e Especialista em Integração Java. O projeto base do microsserviço Spring Boot (patient-fhir-service) para o TCC (Design Science Research) já foi gerado. Ele consome eventos de um banco de dados legado via RabbitMQ (Debezium), extrai dados com jayway-jsonpath e constrói recursos HL7 FHIR com hapi-fhir-structures-r4.

Objetivo da Tarefa:
Refatorar e elevar a maturidade da engenharia de software do projeto atual, aplicando padrões corporativos de resiliência, desacoplamento e testabilidade.

Execute as seguintes 4 missões de refatoração no código existente:

Missão 1: Refatoração para Arquitetura Hexagonal (Ports and Adapters)
Reestruture as diretorias (pacotes) do microsserviço para garantir o isolamento do domínio. Não utilize a estrutura clássica MVC.

Crie o pacote domain: Deve conter as regras de negócio puras, a lógica do HAPI FHIR (FhirResourceBuilder) e os modelos internos. Restrição: Este pacote não pode ter nenhuma anotação do Spring AMQP ou RabbitMQ.

Crie o pacote infrastructure: Deve conter o @RabbitListener (adaptador de entrada), as configurações do Spring e a comunicação com o RabbitMQ.

Crie o pacote application: Deve conter os Use Cases (ex: ProcessPatientEventUseCase) que orquestram a chamada, recebendo o JSON da infraestrutura, acionando o mapeamento e o domínio.

Missão 2: Externalização de Regras (Metadata-Driven Real)
Elimine as expressões hardcoded do jayway-jsonpath no código Java.

Crie um ficheiro mapping-rules.yml na diretoria src/main/resources (ou adicione ao application.yml). Defina as chaves e os paths dinâmicos (ex: fhir.mapping.patient.name: "$.payload.after.nm_pac_completo").

Refatore a classe SemanticMapper para que ela receba essas regras injetadas (via @ConfigurationProperties ou @Value) e apenas itere sobre elas, provando que a aplicação não precisa ser recompilada se a estrutura do banco legado mudar.

Missão 3: Resiliência de Mensageria (Dead Letter Queue - DLQ)
Sistemas críticos de saúde não podem perder eventos se houver uma falha de parsing (ex: data inválida).

Refatore a classe de configuração do RabbitMQ.

Crie uma Dead Letter Exchange (DLX) e vincule uma fila de DLQ (ex: patient-fhir-dlq).

Configure a fila principal (patient-fhir-queue) com os argumentos x-dead-letter-exchange e x-dead-letter-routing-key.

Garanta que o @RabbitListener rejeite a mensagem (sem requeue) em caso de Exception, enviando-a automaticamente para a DLQ.

Missão 4: Validação com Testcontainers (Integração)
Adicione o rigor metodológico exigido pela Design Science Research com testes de integração reais.

Adicione as dependências do testcontainers e testcontainers-rabbitmq no pom.xml.

Crie uma classe de teste de integração (ex: PatientIntegrationTest) anotada com @SpringBootTest e @Testcontainers.

Configure um RabbitMQContainer no teste para subir uma instância Docker efémera.

Escreva um teste que: envie um JSON mock simulando o Debezium para a fila, aguarde o processamento e faça o assert validando se a saída é um JSON HL7 FHIR válido instanciado.

Formato da Resposta Esperada:
Apresente a nova estrutura de pacotes esperada, os blocos adicionais do pom.xml, o conteúdo do application.yml (ou mapping-rules.yml) e o código Java completo das classes refatoradas (Listener, Use Case, Mapper, Configurações do RabbitMQ com DLQ e a classe de Teste com Testcontainers).
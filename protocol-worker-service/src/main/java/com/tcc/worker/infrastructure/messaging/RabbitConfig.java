package com.tcc.worker.infrastructure.messaging;

import org.springframework.amqp.core.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String DLX_NAME = "fhir.dlx";

    @Value("${app.rabbitmq.queue.fhir-generated}")
    private String queueName;

    @Value("${app.rabbitmq.queue.observation-generated:fhir.observation.gerado}")
    private String observationQueueName;

    @Bean
    public DirectExchange dlxExchange() {
        return new DirectExchange(DLX_NAME);
    }

    // --- Fila e DLQ de Beneficiários / Pacientes ---
    @Bean
    public Queue fhirQueue() {
        return QueueBuilder.durable(queueName)
                .withArgument("x-dead-letter-exchange", DLX_NAME)
                .withArgument("x-dead-letter-routing-key", queueName + ".dlq")
                .build();
    }

    @Bean
    public Queue dlqQueue() {
        return QueueBuilder.durable(queueName + ".dlq").build();
    }

    @Bean
    public Binding dlqBinding(Queue dlqQueue, DirectExchange dlxExchange) {
        return BindingBuilder.bind(dlqQueue).to(dlxExchange).with(queueName + ".dlq");
    }

    // --- Fila e DLQ de Exames / Observations ---
    @Bean
    public Queue fhirObservationQueue() {
        return QueueBuilder.durable(observationQueueName)
                .withArgument("x-dead-letter-exchange", DLX_NAME)
                .withArgument("x-dead-letter-routing-key", observationQueueName + ".dlq")
                .build();
    }

    @Bean
    public Queue dlqObservationQueue() {
        return QueueBuilder.durable(observationQueueName + ".dlq").build();
    }

    @Bean
    public Binding dlqObservationBinding(Queue dlqObservationQueue, DirectExchange dlxExchange) {
        return BindingBuilder.bind(dlqObservationQueue).to(dlxExchange).with(observationQueueName + ".dlq");
    }

    // --- Fila e DLQ de Despacho RNDS / Servidor FHIR Externo (Topologia Fan-Out) ---
    @Value("${app.rabbitmq.queue.rnds-dispatch:fhir.rnds.despacho}")
    private String rndsDispatchQueueName;

    @Bean
    public Queue fhirRndsQueue() {
        return QueueBuilder.durable(rndsDispatchQueueName)
                .withArgument("x-dead-letter-exchange", DLX_NAME)
                .withArgument("x-dead-letter-routing-key", rndsDispatchQueueName + ".dlq")
                .build();
    }

    @Bean
    public Queue dlqRndsQueue() {
        return QueueBuilder.durable(rndsDispatchQueueName + ".dlq").build();
    }

    @Bean
    public Binding dlqRndsBinding(Queue dlqRndsQueue, DirectExchange dlxExchange) {
        return BindingBuilder.bind(dlqRndsQueue).to(dlxExchange).with(rndsDispatchQueueName + ".dlq");
    }
}

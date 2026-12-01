package com.tcc.patient.infrastructure;

import org.springframework.amqp.core.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String QUEUE_NAME = "cdc.clinic_legacy.operadora.tb_beneficiario";
    public static final String EXCHANGE_NAME = "cdc.exchange";
    public static final String ROUTING_KEY = "cdc.events";

    public static final String DLX_NAME = "cdc.dlx";
    public static final String DLQ_NAME = "patient-fhir-dlq";
    public static final String DLQ_ROUTING_KEY = "patient-fhir-dlq.events";

    @Bean
    public DirectExchange dlx() {
        return new DirectExchange(DLX_NAME);
    }

    @Bean
    public Queue dlq() {
        return QueueBuilder.durable(DLQ_NAME).build();
    }

    @Bean
    public Binding dlqBinding(Queue dlq, DirectExchange dlx) {
        return BindingBuilder.bind(dlq).to(dlx).with(DLQ_ROUTING_KEY);
    }

    @Bean
    public Queue patientQueue() {
        return QueueBuilder.durable(QUEUE_NAME)
                .withArgument("x-dead-letter-exchange", DLX_NAME)
                .withArgument("x-dead-letter-routing-key", DLQ_ROUTING_KEY)
                .build();
    }

    @Bean
    public TopicExchange exchange() {
        return new TopicExchange(EXCHANGE_NAME);
    }

    @Bean
    public Binding binding(Queue patientQueue, TopicExchange exchange) {
        return BindingBuilder.bind(patientQueue).to(exchange).with(ROUTING_KEY);
    }
}

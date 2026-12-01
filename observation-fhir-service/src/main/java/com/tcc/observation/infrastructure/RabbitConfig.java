package com.tcc.observation.infrastructure;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String QUEUE_NAME = "cdc.clinic_legacy.public.t_exames_resultado";
    public static final String EXCHANGE_NAME = "cdc.exchange";
    public static final String ROUTING_KEY = "cdc.events";

    public static final String DLX_NAME = "cdc.dlx";
    public static final String DLQ_NAME = "observation-fhir-dlq";
    public static final String DLQ_ROUTING_KEY = "observation-fhir-dlq.events";

    public static final String OUTPUT_QUEUE_NAME = "fhir.observation.gerado";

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
    public Queue observationQueue() {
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
    public Binding binding(Queue observationQueue, TopicExchange exchange) {
        return BindingBuilder.bind(observationQueue).to(exchange).with(ROUTING_KEY);
    }

    @Bean
    public Queue observationOutputQueue() {
        return QueueBuilder.durable(OUTPUT_QUEUE_NAME).build();
    }
}

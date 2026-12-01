$baseDir = "C:\DEV\Projetos\JAVA\TCC"

$patientPkg = "$baseDir\patient-fhir-service\src\main\java\com\tcc\patient"
Set-Content -Path "$patientPkg\RabbitConfig.java" -Value @"
package com.tcc.patient;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String QUEUE_NAME = "cdc.clinic_legacy.public.tb_paciente_cadastro";
    public static final String EXCHANGE_NAME = "cdc.exchange";
    public static final String ROUTING_KEY = "cdc.events";

    @Bean
    public Queue patientQueue() {
        return new Queue(QUEUE_NAME, true);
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
"@

$obsPkg = "$baseDir\observation-fhir-service\src\main\java\com\tcc\observation"
Set-Content -Path "$obsPkg\RabbitConfig.java" -Value @"
package com.tcc.observation;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String QUEUE_NAME = "cdc.clinic_legacy.public.t_exames_resultado";
    public static final String EXCHANGE_NAME = "cdc.exchange";
    public static final String ROUTING_KEY = "cdc.events";

    @Bean
    public Queue observationQueue() {
        return new Queue(QUEUE_NAME, true);
    }

    @Bean
    public TopicExchange exchange() {
        return new TopicExchange(EXCHANGE_NAME);
    }

    @Bean
    public Binding binding(Queue observationQueue, TopicExchange exchange) {
        return BindingBuilder.bind(observationQueue).to(exchange).with(ROUTING_KEY);
    }
}
"@

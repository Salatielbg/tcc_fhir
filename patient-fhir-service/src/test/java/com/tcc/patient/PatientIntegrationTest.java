package com.tcc.patient;

import com.tcc.patient.infrastructure.RabbitConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Teste de integração ponta a ponta com RabbitMQ real via Testcontainers.
 * Isolado com a anotação @Tag("integration") para não onerar o ciclo de testes unitários rápidos.
 * Possui fallback gracioso (disabledWithoutDocker = true) caso o daemon do Docker não esteja ativo.
 */
@Tag("integration")
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
@ExtendWith(OutputCaptureExtension.class)
public class PatientIntegrationTest {

    @Container
    static RabbitMQContainer rabbitMQContainer = new RabbitMQContainer("rabbitmq:3-management");

    @DynamicPropertySource
    static void configureRabbit(DynamicPropertyRegistry registry) {
        registry.add("spring.rabbitmq.host", rabbitMQContainer::getHost);
        registry.add("spring.rabbitmq.port", rabbitMQContainer::getAmqpPort);
    }

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Test
    @DisplayName("Deve processar evento CDC de beneficiário via RabbitMQ em contêiner de integração")
    public void testPatientEventProcessing(CapturedOutput output) throws InterruptedException {
        String mockEvent = """
        {
            "payload": {
                "op": "c",
                "source": {
                    "table": "tb_beneficiario"
                },
                "after": {
                    "cd_beneficiario": 999,
                    "nr_carteira": "CART-999"
                }
            }
        }
        """;

        rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE_NAME, RabbitConfig.ROUTING_KEY, mockEvent);

        Thread.sleep(3000);

        assertTrue(output.getOut().contains("Evento CDC recebido") || output.getOut().contains("PatientListener"));
    }
}

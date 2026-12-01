package com.tcc.patient.infrastructure.web;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("TCC II - API de Interoperabilidade CDC-to-FHIR")
                        .description("Interface do Control Plane para gestão de regras de enriquecimento dinâmico em tempo de execução, " +
                                     "invalidação de cache Caffeine e geração sob demanda de recursos e Bundles HL7 FHIR Release 4 " +
                                     "(Patient e Coverage) para o Trabalho de Conclusão de Curso em Sistemas de Informação (UNEMAT).")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("Salatiel Bonfim Gomes")
                                .email("salatielbgomes@gmail.com"))
                        .license(new License()
                                .name("Apache 2.0")
                                .url("https://www.apache.org/licenses/LICENSE-2.0")))
                .servers(List.of(
                        new Server().url("http://localhost:8081").description("Serviço Direto (patient-fhir-service)"),
                        new Server().url("http://localhost:8080/paciente").description("Via API Gateway (gateway-service)")
                ));
    }
}

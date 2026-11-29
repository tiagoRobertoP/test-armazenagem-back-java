package br.com.armazenagem.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

/** Cabeçalho da documentação OpenAPI, exibida em /swagger-ui.html. */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI documentacao() {
        return new OpenAPI().info(new Info()
                .title("Armazenagem")
                .version("v1")
                .description("""
                        API de estoque e armazenamento de ingredientes de uma fábrica de alimentos.

                        O armazém tem 5 compartimentos, de C1 a C5. Cada um guarda um tipo de ingrediente \
                        por vez, com capacidade de 600 kg de secos, 500 L de líquidos ou 400 kg de \
                        refrigerados. Um compartimento que armazenou um tipo hoje só aceita outro tipo \
                        amanhã. Toda entrada e toda saída gera um registro de histórico.

                        Os erros seguem o formato ProblemDetail, com um campo `codigo` que identifica o caso."""));
    }
}

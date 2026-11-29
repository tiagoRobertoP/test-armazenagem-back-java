package br.com.armazenagem;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import br.com.armazenagem.apoio.TesteDeIntegracao;

/** O que cerca a API: documentação OpenAPI, verificação de saúde e logs. */
@ExtendWith(OutputCaptureExtension.class)
class InfraestruturaIntegrationTest extends TesteDeIntegracao {

    // ---------- documentação ----------

    @Test
    void aDocumentacaoOpenApiDescreveTodosOsEndpoints() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Armazenagem"))
                .andExpect(jsonPath("$.paths['/api/v1/ingredientes'].post.summary").value("Cadastra um ingrediente"))
                .andExpect(jsonPath("$.paths['/api/v1/ingredientes'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/ingredientes/{id}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/ingredientes/{id}'].put").exists())
                .andExpect(jsonPath("$.paths['/api/v1/ingredientes/{id}'].delete").exists())
                .andExpect(jsonPath("$.paths['/api/v1/compartimentos'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/compartimentos/{codigo}'].get").exists())
                .andExpect(jsonPath("$.paths['/api/v1/movimentacoes'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/movimentacoes'].get.summary").value("Consulta o histórico"))
                // o histórico não tem alteração nem exclusão
                .andExpect(jsonPath("$.paths['/api/v1/movimentacoes'].put").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/v1/movimentacoes'].delete").doesNotExist())
                // as respostas de erro estão descritas, com o campo "codigo"
                .andExpect(jsonPath("$.paths['/api/v1/movimentacoes'].post.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/movimentacoes'].post.responses['404']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/ingredientes'].post.responses['409']").exists())
                .andExpect(jsonPath("$.components.schemas.Erro.properties.codigo").exists());
    }

    @Test
    void oSwaggerUiAbre() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Swagger UI")));
    }

    // ---------- saúde ----------

    @Test
    void aVerificacaoDeSaudeRespondeESoElaFicaExposta() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/actuator/env")).andExpect(status().isNotFound());
        mockMvc.perform(get("/actuator/beans")).andExpect(status().isNotFound());
    }

    // ---------- logs ----------

    @Test
    void movimentacaoAceitaGeraUmaLinhaDeInfoERecusaGeraUmaDeAviso(CapturedOutput saida) throws Exception {
        int farinha = cadastrarIngrediente("Farinha de trigo", "SECO");

        entrada("C1", farinha, "250.5");
        movimentar("SAIDA", "C1", farinha, "999").andExpect(status().isBadRequest());

        assertThat(saida.getOut())
                .containsPattern("INFO .*Movimentação \\d+ registrada: ENTRADA de 250,5 kg de Farinha de trigo "
                        + "em C1, por Maria Silva")
                .containsPattern("WARN .*Recusa ESTOQUE_INSUFICIENTE: O compartimento C1 tem 250,5 kg de "
                        + "Farinha de trigo");
    }
}

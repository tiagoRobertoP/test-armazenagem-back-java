package br.com.armazenagem.apoio;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

/**
 * Base dos testes que sobem a aplicação inteira sobre o H2 em modo MySQL, com
 * as mesmas migrações do Flyway.
 *
 * <p>Todas as classes filhas compartilham o mesmo contexto e o mesmo banco. Por
 * isso cada teste começa com o relógio no instante inicial e termina apagando
 * o que gravou.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TesteDeIntegracao.RelogioDeTeste.class)
public abstract class TesteDeIntegracao {

    /** 29/11/2026, 12:00 em São Paulo. */
    protected static final Instant MEIO_DIA = Instant.parse("2026-11-29T15:00:00Z");

    protected static final String INGREDIENTES = "/api/v1/ingredientes";
    protected static final String COMPARTIMENTOS = "/api/v1/compartimentos";
    protected static final String MOVIMENTACOES = "/api/v1/movimentacoes";

    @TestConfiguration
    static class RelogioDeTeste {

        @Bean
        @Primary
        RelogioAjustavel relogioAjustavel() {
            return new RelogioAjustavel(MEIO_DIA);
        }
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected RelogioAjustavel relogio;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    private Clock relogioDaAplicacao;

    @BeforeEach
    void relogioNoInstanteInicial() {
        if (relogioDaAplicacao != relogio) {
            throw new IllegalStateException("A aplicação não está usando o relógio de teste.");
        }
        relogio.ajustar(MEIO_DIA);
    }

    @AfterEach
    void limparBanco() {
        jdbc.update("delete from movimentacao");
        jdbc.update("delete from estoque");
        jdbc.update("delete from ingrediente");
        jdbc.update("update compartimento set tipo_atual = null, ultima_movimentacao_em = null");
    }

    /** Cadastra um ingrediente pela API e devolve o id. */
    protected int cadastrarIngrediente(String nome, String tipo) throws Exception {
        String resposta = mockMvc.perform(post(INGREDIENTES).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\": \"%s\", \"tipo\": \"%s\"}".formatted(nome, tipo)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resposta, "$.id");
    }

    /** Envia uma movimentação pela API, sem conferir o resultado. */
    protected ResultActions movimentar(String operacao, String compartimento, int ingredienteId,
            String quantidade) throws Exception {
        return movimentar(operacao, compartimento, ingredienteId, quantidade, "Maria Silva");
    }

    protected ResultActions movimentar(String operacao, String compartimento, int ingredienteId,
            String quantidade, String responsavel) throws Exception {
        return mockMvc.perform(post(MOVIMENTACOES).contentType(MediaType.APPLICATION_JSON).content("""
                {
                  "tipoOperacao": "%s",
                  "compartimento": "%s",
                  "ingredienteId": %d,
                  "quantidade": %s,
                  "responsavel": "%s"
                }
                """.formatted(operacao, compartimento, ingredienteId, quantidade, responsavel)));
    }

    protected void entrada(String compartimento, int ingredienteId, String quantidade) throws Exception {
        movimentar("ENTRADA", compartimento, ingredienteId, quantidade).andExpect(status().isCreated());
    }

    protected void saida(String compartimento, int ingredienteId, String quantidade) throws Exception {
        movimentar("SAIDA", compartimento, ingredienteId, quantidade).andExpect(status().isCreated());
    }
}

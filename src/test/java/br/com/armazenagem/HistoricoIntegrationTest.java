package br.com.armazenagem;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import br.com.armazenagem.apoio.TesteDeIntegracao;

/**
 * Consulta do histórico contra um banco de verdade: cada filtro isolado, os
 * filtros combinados, o período em dias do armazém, a paginação e a ordenação.
 *
 * <p>Cada movimentação do cenário tem uma quantidade diferente, e é por ela que
 * os testes identificam quais vieram e em que ordem.
 */
class HistoricoIntegrationTest extends TesteDeIntegracao {

    private static final String QUANTIDADES = "$.conteudo[*].quantidade";

    private int farinha;
    private int leite;
    private int manteiga;

    /**
     * <pre>
     *  qtd  quando (São Paulo)   operação  ingrediente  comp.  responsável
     *  100  27/11 10:00          ENTRADA   farinha      C1     Maria Silva
     *  200  28/11 23:30          ENTRADA   leite        C2     João Souza     (em UTC já é dia 29)
     *   40  29/11 09:00          SAIDA     farinha      C1     Maria Silva
     *   50  29/11 15:00          ENTRADA   manteiga     C3     Ana Maria
     *   60  30/11 00:10          SAIDA     leite        C2     joão souza
     * </pre>
     */
    @BeforeEach
    void cenario() throws Exception {
        farinha = cadastrarIngrediente("Farinha de trigo", "SECO");
        leite = cadastrarIngrediente("Leite", "LIQUIDO");
        manteiga = cadastrarIngrediente("Manteiga", "REFRIGERADO");

        em("2026-11-27T13:00:00Z", "ENTRADA", "C1", farinha, "100", "Maria Silva");
        em("2026-11-29T02:30:00Z", "ENTRADA", "C2", leite, "200", "João Souza");
        em("2026-11-29T12:00:00Z", "SAIDA", "C1", farinha, "40", "Maria Silva");
        em("2026-11-29T18:00:00Z", "ENTRADA", "C3", manteiga, "50", "Ana Maria");
        em("2026-11-30T03:10:00Z", "SAIDA", "C2", leite, "60", "joão souza");
    }

    // ---------- sem filtros ----------

    @Test
    void semFiltrosTrazTudoDaMaisRecenteParaAMaisAntiga() throws Exception {
        historico()
                .andExpect(jsonPath(QUANTIDADES, contains(60.0, 50.0, 40.0, 200.0, 100.0)))
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.tamanho").value(20))
                .andExpect(jsonPath("$.totalElementos").value(5))
                .andExpect(jsonPath("$.totalPaginas").value(1));
    }

    @Test
    void cadaItemTrazOsDadosExigidosDoHistorico() throws Exception {
        historico("tipoIngrediente", "REFRIGERADO")
                .andExpect(jsonPath("$.conteudo", hasSize(1)))
                .andExpect(jsonPath("$.conteudo[0].id").isNumber())
                .andExpect(jsonPath("$.conteudo[0].dataHora").value("2026-11-29T18:00:00Z"))
                .andExpect(jsonPath("$.conteudo[0].tipoOperacao").value("ENTRADA"))
                .andExpect(jsonPath("$.conteudo[0].quantidade").value(50.0))
                .andExpect(jsonPath("$.conteudo[0].unidade").value("KG"))
                .andExpect(jsonPath("$.conteudo[0].tipoIngrediente").value("REFRIGERADO"))
                .andExpect(jsonPath("$.conteudo[0].responsavel").value("Ana Maria"))
                .andExpect(jsonPath("$.conteudo[0].compartimento").value("C3"))
                .andExpect(jsonPath("$.conteudo[0].ingrediente.id").value(manteiga))
                .andExpect(jsonPath("$.conteudo[0].ingrediente.nome").value("Manteiga"));
    }

    // ---------- cada filtro isolado ----------

    @Test
    void filtroPorCompartimento() throws Exception {
        historico("compartimento", "C1").andExpect(jsonPath(QUANTIDADES, contains(40.0, 100.0)));
        historico("compartimento", "c2").andExpect(jsonPath(QUANTIDADES, contains(60.0, 200.0)));
        historico("compartimento", "C5").andExpect(jsonPath("$.conteudo", hasSize(0)));
        historico("compartimento", "C9").andExpect(jsonPath("$.conteudo", hasSize(0)));
    }

    @Test
    void filtroPorIngrediente() throws Exception {
        historico("ingredienteId", String.valueOf(leite)).andExpect(jsonPath(QUANTIDADES, contains(60.0, 200.0)));
        historico("ingredienteId", String.valueOf(manteiga)).andExpect(jsonPath(QUANTIDADES, contains(50.0)));
        historico("ingredienteId", "999999").andExpect(jsonPath("$.conteudo", hasSize(0)));
    }

    @Test
    void filtroPorTipoDeIngrediente() throws Exception {
        historico("tipoIngrediente", "SECO").andExpect(jsonPath(QUANTIDADES, contains(40.0, 100.0)));
        historico("tipoIngrediente", "LIQUIDO").andExpect(jsonPath(QUANTIDADES, contains(60.0, 200.0)));
    }

    @Test
    void filtroPorOperacao() throws Exception {
        historico("tipoOperacao", "ENTRADA").andExpect(jsonPath(QUANTIDADES, contains(50.0, 200.0, 100.0)));
        historico("tipoOperacao", "SAIDA").andExpect(jsonPath(QUANTIDADES, contains(60.0, 40.0)));
    }

    @Test
    void filtroPorResponsavelContemOTextoSemDiferenciarMaiusculas() throws Exception {
        // "Maria Silva" duas vezes e "Ana Maria"
        historico("responsavel", "maria").andExpect(jsonPath(QUANTIDADES, contains(50.0, 40.0, 100.0)));
        // "João Souza" e "joão souza"
        historico("responsavel", "JOÃO").andExpect(jsonPath(QUANTIDADES, contains(60.0, 200.0)));
        historico("responsavel", "  silva ").andExpect(jsonPath(QUANTIDADES, contains(40.0, 100.0)));
        historico("responsavel", "%").andExpect(jsonPath("$.conteudo", hasSize(0)));
    }

    // ---------- período ----------

    @Test
    void periodoContaOsDiasNoHorarioDoArmazem() throws Exception {
        // 23:30 de 28/11 em São Paulo é 02:30 de 29/11 em UTC: pertence ao dia 28.
        historico("de", "2026-11-28", "ate", "2026-11-28").andExpect(jsonPath(QUANTIDADES, contains(200.0)));
        historico("de", "2026-11-29", "ate", "2026-11-29").andExpect(jsonPath(QUANTIDADES, contains(50.0, 40.0)));
        // 00:10 de 30/11 em São Paulo pertence ao dia 30.
        historico("de", "2026-11-30", "ate", "2026-11-30").andExpect(jsonPath(QUANTIDADES, contains(60.0)));
    }

    @Test
    void periodoAbertoDeUmLado() throws Exception {
        historico("de", "2026-11-29").andExpect(jsonPath(QUANTIDADES, contains(60.0, 50.0, 40.0)));
        historico("ate", "2026-11-28").andExpect(jsonPath(QUANTIDADES, contains(200.0, 100.0)));
        historico("de", "2026-12-01").andExpect(jsonPath("$.conteudo", hasSize(0)));
    }

    @Test
    void inicioPosteriorAoFimRetorna400() throws Exception {
        mockMvc.perform(get(MOVIMENTACOES).param("de", "2026-11-30").param("ate", "2026-11-29"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
                .andExpect(jsonPath("$.detail").value(
                        "O início do período (2026-11-30) é posterior ao fim (2026-11-29)."));
    }

    // ---------- filtros combinados ----------

    @Test
    void filtrosCombinados() throws Exception {
        historico("compartimento", "C1", "tipoOperacao", "SAIDA").andExpect(jsonPath(QUANTIDADES, contains(40.0)));

        historico("tipoIngrediente", "LIQUIDO", "responsavel", "joão", "de", "2026-11-28", "ate", "2026-11-29")
                .andExpect(jsonPath(QUANTIDADES, contains(200.0)));

        historico("compartimento", "C2", "ingredienteId", String.valueOf(leite), "tipoIngrediente", "LIQUIDO",
                "tipoOperacao", "SAIDA", "responsavel", "souza", "de", "2026-11-30", "ate", "2026-11-30")
                .andExpect(jsonPath(QUANTIDADES, contains(60.0)));

        // cada filtro existe sozinho, mas nenhuma movimentação atende aos dois
        historico("compartimento", "C3", "tipoOperacao", "SAIDA")
                .andExpect(jsonPath("$.conteudo", hasSize(0)))
                .andExpect(jsonPath("$.totalElementos").value(0))
                .andExpect(jsonPath("$.totalPaginas").value(0));
    }

    // ---------- paginação ----------

    @Test
    void paginacao() throws Exception {
        historico("size", "2")
                .andExpect(jsonPath(QUANTIDADES, contains(60.0, 50.0)))
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.tamanho").value(2))
                .andExpect(jsonPath("$.totalElementos").value(5))
                .andExpect(jsonPath("$.totalPaginas").value(3));
        historico("size", "2", "page", "1").andExpect(jsonPath(QUANTIDADES, contains(40.0, 200.0)));
        historico("size", "2", "page", "2").andExpect(jsonPath(QUANTIDADES, contains(100.0)));

        // além da última página: vazia, mas com os totais
        historico("size", "2", "page", "9")
                .andExpect(jsonPath("$.conteudo", hasSize(0)))
                .andExpect(jsonPath("$.totalElementos").value(5));
    }

    @Test
    void paginacaoRespeitaOsFiltros() throws Exception {
        historico("tipoOperacao", "ENTRADA", "size", "2", "page", "1")
                .andExpect(jsonPath(QUANTIDADES, contains(100.0)))
                .andExpect(jsonPath("$.totalElementos").value(3))
                .andExpect(jsonPath("$.totalPaginas").value(2));
    }

    @Test
    void tamanhoAcimaDe100EReduzido() throws Exception {
        historico("size", "500")
                .andExpect(jsonPath("$.tamanho").value(100))
                .andExpect(jsonPath("$.conteudo", hasSize(5)));
    }

    @Test
    void paginaOuTamanhoInvalidosRetornam400() throws Exception {
        mockMvc.perform(get(MOVIMENTACOES).param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"));
        mockMvc.perform(get(MOVIMENTACOES).param("size", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"));
    }

    // ---------- ordenação ----------

    @Test
    void ordenacao() throws Exception {
        historico("sort", "dataHora,asc").andExpect(jsonPath(QUANTIDADES, contains(100.0, 200.0, 40.0, 50.0, 60.0)));
        historico("sort", "quantidade,desc").andExpect(jsonPath(QUANTIDADES, contains(200.0, 100.0, 60.0, 50.0, 40.0)));
        historico("sort", "quantidade").andExpect(jsonPath(QUANTIDADES, contains(40.0, 50.0, 60.0, 100.0, 200.0)));

        mockMvc.perform(get(MOVIMENTACOES).param("sort", "senha,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
                .andExpect(jsonPath("$.detail", containsString("A ordenação 'senha,asc' é inválida.")));
    }

    // ---------- apoio ----------

    /** Registra uma movimentação com o relógio no instante dado. */
    private void em(String instante, String operacao, String compartimento, int ingredienteId, String quantidade,
            String responsavel) throws Exception {
        relogio.ajustar(Instant.parse(instante));
        movimentar(operacao, compartimento, ingredienteId, quantidade, responsavel).andExpect(status().isCreated());
    }

    /** Consulta o histórico; os argumentos são pares nome, valor. */
    private ResultActions historico(String... parametros) throws Exception {
        MockHttpServletRequestBuilder requisicao = get(MOVIMENTACOES);
        for (int i = 0; i < parametros.length; i += 2) {
            requisicao.param(parametros[i], parametros[i + 1]);
        }
        return mockMvc.perform(requisicao).andExpect(status().isOk());
    }
}

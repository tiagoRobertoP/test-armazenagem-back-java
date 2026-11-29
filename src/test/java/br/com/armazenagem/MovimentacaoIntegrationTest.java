package br.com.armazenagem;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;

import br.com.armazenagem.apoio.TesteDeIntegracao;
import br.com.armazenagem.domain.TipoOperacao;
import br.com.armazenagem.dto.MovimentacaoRequest;
import br.com.armazenagem.exception.CodigoErro;
import br.com.armazenagem.exception.RegraDeNegocioException;
import br.com.armazenagem.service.MovimentacaoService;

/**
 * Entradas e saídas com a aplicação inteira e um banco de verdade: as regras
 * de armazenamento, a virada do dia, a transação e a concorrência.
 */
class MovimentacaoIntegrationTest extends TesteDeIntegracao {

    @Autowired
    private MovimentacaoService movimentacaoService;

    // ---------- caminho feliz ----------

    @Test
    void entradaESaidaAparecemNoCompartimentoENoHistorico() throws Exception {
        int farinha = cadastrarIngrediente("Farinha de trigo", "SECO");
        int acucar = cadastrarIngrediente("Açúcar", "SECO");

        movimentar("ENTRADA", "C1", farinha, "250.5")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.dataHora").value("2026-11-29T15:00:00Z"))
                .andExpect(jsonPath("$.tipoOperacao").value("ENTRADA"))
                .andExpect(jsonPath("$.quantidade").value(250.5))
                .andExpect(jsonPath("$.unidade").value("KG"))
                .andExpect(jsonPath("$.tipoIngrediente").value("SECO"))
                .andExpect(jsonPath("$.responsavel").value("Maria Silva"))
                .andExpect(jsonPath("$.compartimento").value("C1"))
                .andExpect(jsonPath("$.ingrediente.id").value(farinha))
                .andExpect(jsonPath("$.ingrediente.nome").value("Farinha de trigo"));
        entrada("C1", acucar, "100");
        saida("C1", farinha, "50.5");

        mockMvc.perform(get(COMPARTIMENTOS + "/C1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipoAtual").value("SECO"))
                .andExpect(jsonPath("$.unidade").value("KG"))
                .andExpect(jsonPath("$.capacidadeMaxima").value(600.0))
                .andExpect(jsonPath("$.quantidadeOcupada").value(300.0))
                .andExpect(jsonPath("$.quantidadeDisponivel").value(300.0))
                .andExpect(jsonPath("$.vazio").value(false))
                .andExpect(jsonPath("$.trocaDeTipoLiberadaEm").value(nullValue()))
                .andExpect(jsonPath("$.itens", hasSize(2)))
                .andExpect(jsonPath("$.itens[0].nome").value("Açúcar"))
                .andExpect(jsonPath("$.itens[0].quantidade").value(100.0))
                .andExpect(jsonPath("$.itens[1].nome").value("Farinha de trigo"))
                .andExpect(jsonPath("$.itens[1].quantidade").value(200.0));

        // os outros compartimentos não foram afetados
        mockMvc.perform(get(COMPARTIMENTOS + "/C2"))
                .andExpect(jsonPath("$.vazio").value(true))
                .andExpect(jsonPath("$.tipoAtual").value(nullValue()));

        assertThat(totalDeMovimentacoes()).isEqualTo(3);
        assertThat(jdbc.queryForList("""
                select tipo_operacao, quantidade, tipo_ingrediente, unidade, responsavel
                from movimentacao order by id
                """))
                .extracting(linha -> linha.get("tipo_operacao") + " " + linha.get("quantidade") + " "
                        + linha.get("tipo_ingrediente") + " " + linha.get("unidade") + " " + linha.get("responsavel"))
                .containsExactly(
                        "ENTRADA 250.500 SECO KG Maria Silva",
                        "ENTRADA 100.000 SECO KG Maria Silva",
                        "SAIDA 50.500 SECO KG Maria Silva");
    }

    // ---------- as quatro recusas ----------

    @Test
    void entradaDeOutroTipoEmCompartimentoOcupadoERecusada() throws Exception {
        int farinha = cadastrarIngrediente("Farinha de trigo", "SECO");
        int leite = cadastrarIngrediente("Leite", "LIQUIDO");
        entrada("C1", farinha, "100");

        movimentar("ENTRADA", "C1", leite, "50")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("TIPO_INCOMPATIVEL"))
                .andExpect(jsonPath("$.detail").value("O compartimento C1 está armazenando ingredientes secos e "
                        + "não pode receber um ingrediente líquido."));

        assertThat(totalDeMovimentacoes()).isEqualTo(1);
    }

    @Test
    void entradaAcimaDaCapacidadeERecusada() throws Exception {
        int manteiga = cadastrarIngrediente("Manteiga", "REFRIGERADO");
        entrada("C2", manteiga, "300");

        movimentar("ENTRADA", "C2", manteiga, "100.001")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("CAPACIDADE_EXCEDIDA"))
                .andExpect(jsonPath("$.detail").value("O compartimento C2 comporta 400 kg de ingredientes "
                        + "refrigerados e tem 100 kg livres; a entrada de 100,001 kg não cabe."));

        // o que cabe exatamente é aceito
        entrada("C2", manteiga, "100");
        mockMvc.perform(get(COMPARTIMENTOS + "/C2"))
                .andExpect(jsonPath("$.quantidadeOcupada").value(400.0))
                .andExpect(jsonPath("$.quantidadeDisponivel").value(0.0));
        assertThat(totalDeMovimentacoes()).isEqualTo(2);
    }

    @Test
    void saidaAcimaDoSaldoERecusada() throws Exception {
        int leite = cadastrarIngrediente("Leite", "LIQUIDO");
        int oleo = cadastrarIngrediente("Óleo de soja", "LIQUIDO");
        entrada("C3", leite, "100");

        movimentar("SAIDA", "C3", leite, "150")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("ESTOQUE_INSUFICIENTE"))
                .andExpect(jsonPath("$.detail").value("O compartimento C3 tem 100 L de Leite; não é possível "
                        + "retirar 150 L."));

        // o compartimento tem líquido, mas não este ingrediente
        movimentar("SAIDA", "C3", oleo, "10")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("ESTOQUE_INSUFICIENTE"))
                .andExpect(jsonPath("$.detail").value("O compartimento C3 não tem Óleo de soja em estoque; não é "
                        + "possível retirar 10 L."));

        assertThat(saldo("C3", leite)).isEqualByComparingTo("100");
        assertThat(totalDeMovimentacoes()).isEqualTo(1);
    }

    @Test
    void compartimentoEsvaziadoSoAceitaOutroTipoNoDiaSeguinte() throws Exception {
        int farinha = cadastrarIngrediente("Farinha de trigo", "SECO");
        int leite = cadastrarIngrediente("Leite", "LIQUIDO");
        entrada("C1", farinha, "100");
        saida("C1", farinha, "100");

        // vazio, mas ainda preso ao tipo de hoje
        mockMvc.perform(get(COMPARTIMENTOS + "/C1"))
                .andExpect(jsonPath("$.vazio").value(true))
                .andExpect(jsonPath("$.tipoAtual").value("SECO"))
                .andExpect(jsonPath("$.quantidadeDisponivel").value(600.0))
                .andExpect(jsonPath("$.trocaDeTipoLiberadaEm").value("2026-11-30"))
                .andExpect(jsonPath("$.itens", hasSize(0)));

        movimentar("ENTRADA", "C1", leite, "50")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("TROCA_DE_TIPO_NO_MESMO_DIA"))
                .andExpect(jsonPath("$.detail").value("O compartimento C1 armazenou ingredientes secos hoje e só "
                        + "pode receber outro tipo a partir de 30/11/2026."));

        // ainda hoje, às 23:59 em São Paulo: continua recusado
        relogio.ajustar(Instant.parse("2026-11-30T02:59:00Z"));
        movimentar("ENTRADA", "C1", leite, "50")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("TROCA_DE_TIPO_NO_MESMO_DIA"));

        // o mesmo tipo continua aceito no mesmo dia
        entrada("C1", farinha, "10");
        saida("C1", farinha, "10");

        // 00:01 do dia seguinte: liberado
        relogio.avancar(Duration.ofMinutes(2));
        mockMvc.perform(get(COMPARTIMENTOS + "/C1"))
                .andExpect(jsonPath("$.tipoAtual").value(nullValue()))
                .andExpect(jsonPath("$.trocaDeTipoLiberadaEm").value(nullValue()));

        entrada("C1", leite, "50");
        mockMvc.perform(get(COMPARTIMENTOS + "/C1"))
                .andExpect(jsonPath("$.tipoAtual").value("LIQUIDO"))
                .andExpect(jsonPath("$.unidade").value("L"))
                .andExpect(jsonPath("$.capacidadeMaxima").value(500.0))
                .andExpect(jsonPath("$.quantidadeOcupada").value(50.0));
    }

    // ---------- não encontrados ----------

    @Test
    void compartimentoOuIngredienteInexistenteRetorna404() throws Exception {
        int farinha = cadastrarIngrediente("Farinha de trigo", "SECO");

        movimentar("ENTRADA", "C9", farinha, "10")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));
        movimentar("ENTRADA", "C1", 999_999, "10")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));

        assertThat(totalDeMovimentacoes()).isZero();
    }

    // ---------- ingrediente com movimentações ----------

    @Test
    void ingredienteMovimentadoNaoTrocaDeTipoNemPodeSerExcluido() throws Exception {
        int farinha = cadastrarIngrediente("Farinha de trigo", "SECO");
        entrada("C1", farinha, "10");

        mockMvc.perform(put(INGREDIENTES + "/" + farinha).contentType(MediaType.APPLICATION_JSON).content("""
                        {"nome": "Farinha de trigo", "tipo": "LIQUIDO"}
                        """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("INGREDIENTE_EM_USO"));

        mockMvc.perform(delete(INGREDIENTES + "/" + farinha))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("INGREDIENTE_EM_USO"));

        // trocar só o nome continua permitido
        mockMvc.perform(put(INGREDIENTES + "/" + farinha).contentType(MediaType.APPLICATION_JSON).content("""
                        {"nome": "Farinha de trigo tipo 1", "tipo": "SECO"}
                        """))
                .andExpect(status().isOk());
    }

    // ---------- não existe movimentação sem histórico ----------

    @Test
    void seOHistoricoNaoPuderSerGravadoOEstoqueNaoMuda() throws Exception {
        int farinha = cadastrarIngrediente("Farinha de trigo", "SECO");
        entrada("C1", farinha, "100");

        // Chamando o serviço direto, sem a validação da API, um responsável com
        // mais de 100 caracteres não cabe na coluna e a gravação do histórico
        // falha no banco, depois de o saldo já ter sido alterado na transação.
        MovimentacaoRequest comResponsavelLongoDemais = new MovimentacaoRequest(
                TipoOperacao.ENTRADA, "C1", (long) farinha, new BigDecimal("50"), "x".repeat(150));

        assertThatThrownBy(() -> movimentacaoService.registrar(comResponsavelLongoDemais))
                .isInstanceOf(DataAccessException.class);

        assertThat(saldo("C1", farinha)).isEqualByComparingTo("100");
        assertThat(totalDeMovimentacoes()).isEqualTo(1);
    }

    @Test
    void falhaNaPrimeiraEntradaNaoDeixaSaldoNemTipoNoCompartimento() throws Exception {
        int leite = cadastrarIngrediente("Leite", "LIQUIDO");
        MovimentacaoRequest comResponsavelLongoDemais = new MovimentacaoRequest(
                TipoOperacao.ENTRADA, "C4", (long) leite, new BigDecimal("50"), "x".repeat(150));

        assertThatThrownBy(() -> movimentacaoService.registrar(comResponsavelLongoDemais))
                .isInstanceOf(DataAccessException.class);

        assertThat(jdbc.queryForObject("select count(*) from estoque", Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select tipo_atual from compartimento where codigo = 'C4'", String.class))
                .isNull();
        assertThat(totalDeMovimentacoes()).isZero();
    }

    // ---------- concorrência ----------

    @Test
    void entradasSimultaneasNaoUltrapassamACapacidade() throws Exception {
        int farinha = cadastrarIngrediente("Farinha de trigo", "SECO");
        int tentativas = 10;
        MovimentacaoRequest cemQuilos = new MovimentacaoRequest(
                TipoOperacao.ENTRADA, "C5", (long) farinha, new BigDecimal("100"), "Maria Silva");

        // 10 entradas de 100 kg ao mesmo tempo em um compartimento de 600 kg:
        // cada uma cabe sozinha, mas só 6 cabem juntas.
        ExecutorService executor = Executors.newFixedThreadPool(tentativas);
        CountDownLatch largada = new CountDownLatch(1);
        List<Future<CodigoErro>> resultados = new ArrayList<>();
        try {
            for (int i = 0; i < tentativas; i++) {
                Callable<CodigoErro> tentativa = () -> {
                    largada.await();
                    try {
                        movimentacaoService.registrar(cemQuilos);
                        return null;
                    } catch (RegraDeNegocioException recusa) {
                        return recusa.getCodigo();
                    }
                };
                resultados.add(executor.submit(tentativa));
            }
            largada.countDown();

            int aceitas = 0;
            int recusadas = 0;
            for (Future<CodigoErro> resultado : resultados) {
                CodigoErro codigo = resultado.get(30, TimeUnit.SECONDS);
                if (codigo == null) {
                    aceitas++;
                } else {
                    assertThat(codigo).isEqualTo(CodigoErro.CAPACIDADE_EXCEDIDA);
                    recusadas++;
                }
            }

            assertThat(aceitas).isEqualTo(6);
            assertThat(recusadas).isEqualTo(4);
        } finally {
            executor.shutdownNow();
        }

        assertThat(saldo("C5", farinha)).isEqualByComparingTo("600");
        assertThat(totalDeMovimentacoes()).isEqualTo(6);
    }

    // ---------- consultas diretas ao banco ----------

    private int totalDeMovimentacoes() {
        return jdbc.queryForObject("select count(*) from movimentacao", Integer.class);
    }

    private BigDecimal saldo(String compartimento, int ingredienteId) {
        return jdbc.queryForObject("""
                select e.quantidade from estoque e
                join compartimento c on c.id = e.compartimento_id
                where c.codigo = ? and e.ingrediente_id = ?
                """, BigDecimal.class, compartimento, ingredienteId);
    }
}

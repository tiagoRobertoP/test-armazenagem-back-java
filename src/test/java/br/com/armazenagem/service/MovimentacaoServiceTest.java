package br.com.armazenagem.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import br.com.armazenagem.config.ArmazemProperties;
import br.com.armazenagem.config.RelogioDoArmazem;
import br.com.armazenagem.domain.Compartimento;
import br.com.armazenagem.domain.Estoque;
import br.com.armazenagem.domain.Ingrediente;
import br.com.armazenagem.domain.Movimentacao;
import br.com.armazenagem.domain.TipoIngrediente;
import br.com.armazenagem.domain.TipoOperacao;
import br.com.armazenagem.domain.Unidade;
import br.com.armazenagem.dto.MovimentacaoRequest;
import br.com.armazenagem.dto.MovimentacaoResponse;
import br.com.armazenagem.exception.CodigoErro;
import br.com.armazenagem.exception.NaoEncontradoException;
import br.com.armazenagem.exception.RegraDeNegocioException;
import br.com.armazenagem.repository.CompartimentoRepository;
import br.com.armazenagem.repository.EstoqueRepository;
import br.com.armazenagem.repository.IngredienteRepository;
import br.com.armazenagem.repository.MovimentacaoRepository;

/**
 * Regras de armazenamento, uma por teste. Os repositórios são simulados e o
 * relógio é fixo, o que permite testar "hoje" e "amanhã" sem esperar.
 */
@ExtendWith(MockitoExtension.class)
class MovimentacaoServiceTest {

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");

    /** 29/11/2026, 12:00 em São Paulo. */
    private static final Instant MEIO_DIA_DE_HOJE = Instant.parse("2026-11-29T15:00:00Z");
    /** 29/11/2026, 08:00 em São Paulo. */
    private static final Instant HOJE_CEDO = Instant.parse("2026-11-29T11:00:00Z");
    /** 28/11/2026, 15:00 em São Paulo. */
    private static final Instant ONTEM = Instant.parse("2026-11-28T18:00:00Z");

    private static final String RESPONSAVEL = "Maria Silva";

    @Mock
    private CompartimentoRepository compartimentoRepository;
    @Mock
    private IngredienteRepository ingredienteRepository;
    @Mock
    private EstoqueRepository estoqueRepository;
    @Mock
    private MovimentacaoRepository movimentacaoRepository;

    private final Ingrediente farinha = ingrediente(1L, "Farinha de trigo", TipoIngrediente.SECO);
    private final Ingrediente acucar = ingrediente(2L, "Açúcar", TipoIngrediente.SECO);
    private final Ingrediente leite = ingrediente(3L, "Leite", TipoIngrediente.LIQUIDO);
    private final Ingrediente manteiga = ingrediente(4L, "Manteiga", TipoIngrediente.REFRIGERADO);

    @BeforeEach
    void gravacoesDevolvemOProprioObjeto() {
        lenient().when(estoqueRepository.save(any(Estoque.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(movimentacaoRepository.save(any(Movimentacao.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(compartimentoRepository.save(any(Compartimento.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    // =====================================================================
    @Nested
    class Entrada {

        @Test
        void emCompartimentoNuncaUsadoAceitaEDefineOTipo() {
            Compartimento c1 = compartimento("C1", null, null);
            dadoCompartimentoVazio(c1, farinha);

            MovimentacaoResponse resposta = servicoEm(MEIO_DIA_DE_HOJE).registrar(entrada("C1", farinha, "250"));

            assertThat(c1.getTipoAtual()).isEqualTo(TipoIngrediente.SECO);
            assertThat(c1.getUltimaMovimentacaoEm()).isEqualTo(MEIO_DIA_DE_HOJE);
            assertThat(estoqueGravado().getQuantidade()).isEqualByComparingTo("250");
            assertThat(resposta.tipoOperacao()).isEqualTo(TipoOperacao.ENTRADA);
            assertThat(resposta.compartimento()).isEqualTo("C1");
        }

        @Test
        void doMesmoTipoComEspacoAceitaESomaAoSaldo() {
            Compartimento c1 = compartimento("C1", TipoIngrediente.SECO, HOJE_CEDO);
            Estoque saldoDeFarinha = new Estoque(c1, farinha, new BigDecimal("100.000"));
            dado(c1, farinha, "100", saldoDeFarinha);

            servicoEm(MEIO_DIA_DE_HOJE).registrar(entrada("C1", farinha, "250.5"));

            assertThat(saldoDeFarinha.getQuantidade()).isEqualByComparingTo("350.5");
            assertThat(c1.getTipoAtual()).isEqualTo(TipoIngrediente.SECO);
            assertThat(c1.getUltimaMovimentacaoEm()).isEqualTo(MEIO_DIA_DE_HOJE);
        }

        @Test
        void deSegundoIngredienteDoMesmoTipoAceitaECriaNovoSaldo() {
            // C1 já tem 100 kg de farinha; o açúcar ainda não tem saldo lá.
            Compartimento c1 = compartimento("C1", TipoIngrediente.SECO, HOJE_CEDO);
            dado(c1, acucar, "100", null);

            servicoEm(MEIO_DIA_DE_HOJE).registrar(entrada("C1", acucar, "50"));

            Estoque novo = estoqueGravado();
            assertThat(novo.getIngrediente()).isSameAs(acucar);
            assertThat(novo.getCompartimento()).isSameAs(c1);
            assertThat(novo.getQuantidade()).isEqualByComparingTo("50");
        }

        @Test
        void queOcupaExatamenteACapacidadeAceita() {
            Compartimento c1 = compartimento("C1", TipoIngrediente.SECO, HOJE_CEDO);
            Estoque saldoDeFarinha = new Estoque(c1, farinha, new BigDecimal("350.000"));
            dado(c1, farinha, "350", saldoDeFarinha);

            servicoEm(MEIO_DIA_DE_HOJE).registrar(entrada("C1", farinha, "250"));

            assertThat(saldoDeFarinha.getQuantidade()).isEqualByComparingTo("600");
        }

        @Test
        void quePassaDaCapacidadePorUmGramaRecusa() {
            Compartimento c1 = compartimento("C1", TipoIngrediente.SECO, HOJE_CEDO);
            Estoque saldoDeFarinha = new Estoque(c1, farinha, new BigDecimal("350.000"));
            dado(c1, farinha, "350", saldoDeFarinha);

            RegraDeNegocioException erro = recusa(() ->
                    servicoEm(MEIO_DIA_DE_HOJE).registrar(entrada("C1", farinha, "250.001")));

            assertThat(erro.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(erro.getCodigo()).isEqualTo(CodigoErro.CAPACIDADE_EXCEDIDA);
            assertThat(erro).hasMessage("O compartimento C1 comporta 600 kg de ingredientes secos e tem 250 kg "
                    + "livres; a entrada de 250,001 kg não cabe.");
            assertThat(saldoDeFarinha.getQuantidade()).isEqualByComparingTo("350");
            nadaFoiGravado();
        }

        @Test
        void aCapacidadeContaTodosOsIngredientesDoCompartimento() {
            // 500 kg no total (farinha + açúcar); o saldo só de açúcar é 100 kg.
            Compartimento c1 = compartimento("C1", TipoIngrediente.SECO, HOJE_CEDO);
            dado(c1, acucar, "500", new Estoque(c1, acucar, new BigDecimal("100.000")));

            RegraDeNegocioException erro = recusa(() ->
                    servicoEm(MEIO_DIA_DE_HOJE).registrar(entrada("C1", acucar, "150")));

            assertThat(erro.getCodigo()).isEqualTo(CodigoErro.CAPACIDADE_EXCEDIDA);
            assertThat(erro).hasMessageContaining("tem 100 kg livres");
        }

        @ParameterizedTest(name = "{0}: cabem {1}, não cabem {2}")
        @CsvSource({
                "SECO,        600, 600.001",
                "LIQUIDO,     500, 500.001",
                "REFRIGERADO, 400, 400.001",
        })
        void aCapacidadeEADoTipoDoIngrediente(TipoIngrediente tipo, String cabe, String naoCabe) {
            Ingrediente ingrediente = ingrediente(9L, "Qualquer", tipo);

            Compartimento vazio = compartimento("C1", null, null);
            dadoCompartimentoVazio(vazio, ingrediente);
            servicoEm(MEIO_DIA_DE_HOJE).registrar(entrada("C1", ingrediente, cabe));
            assertThat(vazio.getTipoAtual()).isEqualTo(tipo);

            Compartimento outroVazio = compartimento("C2", null, null);
            dadoCompartimentoVazio(outroVazio, ingrediente);
            RegraDeNegocioException erro = recusa(() ->
                    servicoEm(MEIO_DIA_DE_HOJE).registrar(entrada("C2", ingrediente, naoCabe)));
            assertThat(erro.getCodigo()).isEqualTo(CodigoErro.CAPACIDADE_EXCEDIDA);
            assertThat(outroVazio.getTipoAtual()).isNull();
        }

        @Test
        void deTipoDiferenteComOCompartimentoOcupadoRecusa() {
            Compartimento c1 = compartimento("C1", TipoIngrediente.SECO, ONTEM);
            dado(c1, leite, "100", null);

            RegraDeNegocioException erro = recusa(() ->
                    servicoEm(MEIO_DIA_DE_HOJE).registrar(entrada("C1", leite, "50")));

            assertThat(erro.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(erro.getCodigo()).isEqualTo(CodigoErro.TIPO_INCOMPATIVEL);
            assertThat(erro).hasMessage("O compartimento C1 está armazenando ingredientes secos e não pode "
                    + "receber um ingrediente líquido.");
            assertThat(c1.getTipoAtual()).isEqualTo(TipoIngrediente.SECO);
            nadaFoiGravado();
        }

        @Test
        void deTipoDiferenteComOCompartimentoEsvaziadoHojeRecusa() {
            Compartimento c1 = compartimento("C1", TipoIngrediente.SECO, HOJE_CEDO);
            dadoCompartimentoVazio(c1, leite);

            RegraDeNegocioException erro = recusa(() ->
                    servicoEm(MEIO_DIA_DE_HOJE).registrar(entrada("C1", leite, "50")));

            assertThat(erro.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(erro.getCodigo()).isEqualTo(CodigoErro.TROCA_DE_TIPO_NO_MESMO_DIA);
            assertThat(erro).hasMessage("O compartimento C1 armazenou ingredientes secos hoje e só pode receber "
                    + "outro tipo a partir de 30/11/2026.");
            assertThat(c1.getTipoAtual()).isEqualTo(TipoIngrediente.SECO);
            assertThat(c1.getUltimaMovimentacaoEm()).isEqualTo(HOJE_CEDO);
            nadaFoiGravado();
        }

        @Test
        void deTipoDiferenteComOCompartimentoEsvaziadoOntemAceitaETrocaOTipo() {
            Compartimento c1 = compartimento("C1", TipoIngrediente.SECO, ONTEM);
            dadoCompartimentoVazio(c1, leite);

            servicoEm(MEIO_DIA_DE_HOJE).registrar(entrada("C1", leite, "500"));

            assertThat(c1.getTipoAtual()).isEqualTo(TipoIngrediente.LIQUIDO);
            assertThat(estoqueGravado().getQuantidade()).isEqualByComparingTo("500");
        }

        @Test
        void aposATrocaValeACapacidadeDoNovoTipo() {
            // Era seco (600 kg); liberado desde ontem, recebe refrigerado (400 kg).
            Compartimento c1 = compartimento("C1", TipoIngrediente.SECO, ONTEM);
            dadoCompartimentoVazio(c1, manteiga);

            RegraDeNegocioException erro = recusa(() ->
                    servicoEm(MEIO_DIA_DE_HOJE).registrar(entrada("C1", manteiga, "450")));

            assertThat(erro.getCodigo()).isEqualTo(CodigoErro.CAPACIDADE_EXCEDIDA);
            assertThat(erro).hasMessageContaining("comporta 400 kg de ingredientes refrigerados");
            assertThat(c1.getTipoAtual()).isEqualTo(TipoIngrediente.SECO);
        }

        @Test
        void doMesmoTipoComOCompartimentoEsvaziadoHojeAceita() {
            Compartimento c1 = compartimento("C1", TipoIngrediente.SECO, HOJE_CEDO);
            dadoCompartimentoVazio(c1, acucar);

            servicoEm(MEIO_DIA_DE_HOJE).registrar(entrada("C1", acucar, "80"));

            assertThat(c1.getTipoAtual()).isEqualTo(TipoIngrediente.SECO);
            assertThat(estoqueGravado().getQuantidade()).isEqualByComparingTo("80");
        }
    }

    // =====================================================================
    @Nested
    class Saida {

        @Test
        void parcialAceitaESubtrai() {
            Compartimento c1 = compartimento("C1", TipoIngrediente.SECO, HOJE_CEDO);
            Estoque saldoDeFarinha = new Estoque(c1, farinha, new BigDecimal("250.000"));
            dadoParaSaida(c1, farinha, saldoDeFarinha);

            MovimentacaoResponse resposta = servicoEm(MEIO_DIA_DE_HOJE).registrar(saida("C1", farinha, "100.25"));

            assertThat(saldoDeFarinha.getQuantidade()).isEqualByComparingTo("149.75");
            assertThat(c1.getUltimaMovimentacaoEm()).isEqualTo(MEIO_DIA_DE_HOJE);
            assertThat(resposta.tipoOperacao()).isEqualTo(TipoOperacao.SAIDA);
        }

        @Test
        void totalZeraOSaldoEMantemOTipoDoCompartimento() {
            Compartimento c1 = compartimento("C1", TipoIngrediente.SECO, ONTEM);
            Estoque saldoDeFarinha = new Estoque(c1, farinha, new BigDecimal("250.000"));
            dadoParaSaida(c1, farinha, saldoDeFarinha);

            servicoEm(MEIO_DIA_DE_HOJE).registrar(saida("C1", farinha, "250"));

            assertThat(saldoDeFarinha.getQuantidade()).isEqualByComparingTo("0");
            // O tipo fica, e a data passa a ser a de hoje: é o que prende o
            // compartimento ao tipo até amanhã.
            assertThat(c1.getTipoAtual()).isEqualTo(TipoIngrediente.SECO);
            assertThat(c1.getUltimaMovimentacaoEm()).isEqualTo(MEIO_DIA_DE_HOJE);
        }

        @Test
        void maiorQueOSaldoDoIngredienteRecusa() {
            Compartimento c1 = compartimento("C1", TipoIngrediente.SECO, HOJE_CEDO);
            Estoque saldoDeFarinha = new Estoque(c1, farinha, new BigDecimal("100.000"));
            dadoParaSaida(c1, farinha, saldoDeFarinha);

            RegraDeNegocioException erro = recusa(() ->
                    servicoEm(MEIO_DIA_DE_HOJE).registrar(saida("C1", farinha, "150")));

            assertThat(erro.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(erro.getCodigo()).isEqualTo(CodigoErro.ESTOQUE_INSUFICIENTE);
            assertThat(erro).hasMessage("O compartimento C1 tem 100 kg de Farinha de trigo; não é possível "
                    + "retirar 150 kg.");
            assertThat(saldoDeFarinha.getQuantidade()).isEqualByComparingTo("100");
            assertThat(c1.getUltimaMovimentacaoEm()).isEqualTo(HOJE_CEDO);
            nadaFoiGravado();
        }

        @Test
        void deIngredienteQueNaoEstaNoCompartimentoRecusa() {
            // C1 tem farinha, mas não açúcar.
            Compartimento c1 = compartimento("C1", TipoIngrediente.SECO, HOJE_CEDO);
            dadoParaSaida(c1, acucar, null);

            RegraDeNegocioException erro = recusa(() ->
                    servicoEm(MEIO_DIA_DE_HOJE).registrar(saida("C1", acucar, "10")));

            assertThat(erro.getCodigo()).isEqualTo(CodigoErro.ESTOQUE_INSUFICIENTE);
            assertThat(erro).hasMessage("O compartimento C1 não tem Açúcar em estoque; não é possível "
                    + "retirar 10 kg.");
            nadaFoiGravado();
        }

        @Test
        void deIngredienteComSaldoZeradoRecusa() {
            Compartimento c1 = compartimento("C1", TipoIngrediente.SECO, HOJE_CEDO);
            dadoParaSaida(c1, farinha, new Estoque(c1, farinha, new BigDecimal("0.000")));

            RegraDeNegocioException erro = recusa(() ->
                    servicoEm(MEIO_DIA_DE_HOJE).registrar(saida("C1", farinha, "0.001")));

            assertThat(erro.getCodigo()).isEqualTo(CodigoErro.ESTOQUE_INSUFICIENTE);
            nadaFoiGravado();
        }
    }

    // =====================================================================
    @Nested
    class Historico {

        @Test
        void entradaAceitaGravaUmaMovimentacaoComTodosOsDados() {
            Compartimento c1 = compartimento("C1", null, null);
            dadoCompartimentoVazio(c1, leite);

            servicoEm(MEIO_DIA_DE_HOJE).registrar(
                    new MovimentacaoRequest(TipoOperacao.ENTRADA, "C1", 3L, new BigDecimal("120.5"), "  Maria Silva "));

            Movimentacao gravada = movimentacaoGravada();
            assertThat(gravada.getDataHora()).isEqualTo(MEIO_DIA_DE_HOJE);
            assertThat(gravada.getTipoOperacao()).isEqualTo(TipoOperacao.ENTRADA);
            assertThat(gravada.getQuantidade()).isEqualTo(new BigDecimal("120.500"));
            assertThat(gravada.getTipoIngrediente()).isEqualTo(TipoIngrediente.LIQUIDO);
            assertThat(gravada.getUnidade()).isEqualTo(Unidade.L);
            assertThat(gravada.getResponsavel()).isEqualTo("Maria Silva");
            assertThat(gravada.getCompartimento()).isSameAs(c1);
            assertThat(gravada.getIngrediente()).isSameAs(leite);
        }

        @Test
        void saidaAceitaGravaUmaMovimentacaoComTodosOsDados() {
            Compartimento c1 = compartimento("C1", TipoIngrediente.SECO, HOJE_CEDO);
            dadoParaSaida(c1, farinha, new Estoque(c1, farinha, new BigDecimal("250.000")));

            MovimentacaoResponse resposta = servicoEm(MEIO_DIA_DE_HOJE).registrar(saida("C1", farinha, "100"));

            Movimentacao gravada = movimentacaoGravada();
            assertThat(gravada.getDataHora()).isEqualTo(MEIO_DIA_DE_HOJE);
            assertThat(gravada.getTipoOperacao()).isEqualTo(TipoOperacao.SAIDA);
            assertThat(gravada.getQuantidade()).isEqualByComparingTo("100");
            assertThat(gravada.getTipoIngrediente()).isEqualTo(TipoIngrediente.SECO);
            assertThat(gravada.getResponsavel()).isEqualTo(RESPONSAVEL);

            assertThat(resposta.dataHora()).isEqualTo(MEIO_DIA_DE_HOJE);
            assertThat(resposta.unidade()).isEqualTo(Unidade.KG);
            assertThat(resposta.tipoIngrediente()).isEqualTo(TipoIngrediente.SECO);
            assertThat(resposta.responsavel()).isEqualTo(RESPONSAVEL);
            assertThat(resposta.ingrediente().id()).isEqualTo(1L);
            assertThat(resposta.ingrediente().nome()).isEqualTo("Farinha de trigo");
        }

        @Test
        void compartimentoInexistenteNaoEncontraENaoGravaNada() {
            when(compartimentoRepository.findByCodigoParaAtualizacao("C9")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> servicoEm(MEIO_DIA_DE_HOJE).registrar(entrada("C9", farinha, "10")))
                    .isInstanceOf(NaoEncontradoException.class)
                    .hasMessageContaining("C9");
            nadaFoiGravado();
        }

        @Test
        void ingredienteInexistenteNaoEncontraENaoGravaNada() {
            Compartimento c1 = compartimento("C1", null, null);
            when(compartimentoRepository.findByCodigoParaAtualizacao("C1")).thenReturn(Optional.of(c1));
            when(ingredienteRepository.findById(99L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> servicoEm(MEIO_DIA_DE_HOJE).registrar(
                    new MovimentacaoRequest(TipoOperacao.ENTRADA, "C1", 99L, BigDecimal.TEN, RESPONSAVEL)))
                    .isInstanceOf(NaoEncontradoException.class)
                    .hasMessage("Ingrediente 99 não encontrado.");
            nadaFoiGravado();
        }

        @Test
        void oCompartimentoECarregadoComBloqueioEOCodigoENormalizado() {
            Compartimento c1 = compartimento("C1", null, null);
            dadoCompartimentoVazio(c1, farinha);

            servicoEm(MEIO_DIA_DE_HOJE).registrar(
                    new MovimentacaoRequest(TipoOperacao.ENTRADA, " c1 ", 1L, BigDecimal.TEN, RESPONSAVEL));

            verify(compartimentoRepository).findByCodigoParaAtualizacao("C1");
            verify(compartimentoRepository, never()).findByCodigo(any());
        }
    }

    // =====================================================================
    @Nested
    class ViradaDoDia {

        /** 29/11 23:59 em São Paulo. */
        private final Instant UM_MINUTO_ANTES_DA_MEIA_NOITE = Instant.parse("2026-11-30T02:59:00Z");
        /** 30/11 00:01 em São Paulo. */
        private final Instant UM_MINUTO_DEPOIS_DA_MEIA_NOITE = Instant.parse("2026-11-30T03:01:00Z");

        @Test
        void saidaAs2359EEntradaDeOutroTipoAs0001Aceita() {
            Compartimento c1 = compartimento("C1", TipoIngrediente.SECO, UM_MINUTO_ANTES_DA_MEIA_NOITE);
            dadoCompartimentoVazio(c1, leite);

            servicoEm(UM_MINUTO_DEPOIS_DA_MEIA_NOITE).registrar(entrada("C1", leite, "50"));

            assertThat(c1.getTipoAtual()).isEqualTo(TipoIngrediente.LIQUIDO);
        }

        @Test
        void saidaAs2358EEntradaDeOutroTipoAs2359Recusa() {
            Instant doisMinutosAntes = Instant.parse("2026-11-30T02:58:00Z");
            Compartimento c1 = compartimento("C1", TipoIngrediente.SECO, doisMinutosAntes);
            dadoCompartimentoVazio(c1, leite);

            RegraDeNegocioException erro = recusa(() ->
                    servicoEm(UM_MINUTO_ANTES_DA_MEIA_NOITE).registrar(entrada("C1", leite, "50")));

            // Em UTC já é dia 30, mas no armazém ainda é dia 29.
            assertThat(erro.getCodigo()).isEqualTo(CodigoErro.TROCA_DE_TIPO_NO_MESMO_DIA);
            assertThat(erro).hasMessageContaining("a partir de 30/11/2026");
        }

        @Test
        void oDiaEODoArmazemENaoODeUtc() {
            // Saída às 22:00 de 28/11 em São Paulo, que em UTC já é dia 29.
            // Ao meio-dia de 29/11 a troca tem de estar liberada.
            Instant ontemANoite = Instant.parse("2026-11-29T01:00:00Z");
            Compartimento c1 = compartimento("C1", TipoIngrediente.SECO, ontemANoite);
            dadoCompartimentoVazio(c1, leite);

            servicoEm(MEIO_DIA_DE_HOJE).registrar(entrada("C1", leite, "50"));

            assertThat(c1.getTipoAtual()).isEqualTo(TipoIngrediente.LIQUIDO);
        }
    }

    // ---------- cenário ----------

    /** Compartimento com {@code ocupado} no total e, para o ingrediente, o saldo dado (ou nenhum). */
    private void dado(Compartimento compartimento, Ingrediente ingrediente, String ocupado, Estoque saldoDoIngrediente) {
        when(compartimentoRepository.findByCodigoParaAtualizacao(compartimento.getCodigo()))
                .thenReturn(Optional.of(compartimento));
        when(ingredienteRepository.findById(ingrediente.getId())).thenReturn(Optional.of(ingrediente));
        when(estoqueRepository.somarQuantidadePorCompartimento(compartimento)).thenReturn(new BigDecimal(ocupado));
        lenient().when(estoqueRepository.findByCompartimentoAndIngrediente(compartimento, ingrediente))
                .thenReturn(Optional.ofNullable(saldoDoIngrediente));
    }

    private void dadoCompartimentoVazio(Compartimento compartimento, Ingrediente ingrediente) {
        dado(compartimento, ingrediente, "0", null);
    }

    /** A saída não consulta a ocupação total, só o saldo do ingrediente. */
    private void dadoParaSaida(Compartimento compartimento, Ingrediente ingrediente, Estoque saldoDoIngrediente) {
        when(compartimentoRepository.findByCodigoParaAtualizacao(compartimento.getCodigo()))
                .thenReturn(Optional.of(compartimento));
        when(ingredienteRepository.findById(ingrediente.getId())).thenReturn(Optional.of(ingrediente));
        when(estoqueRepository.findByCompartimentoAndIngrediente(compartimento, ingrediente))
                .thenReturn(Optional.ofNullable(saldoDoIngrediente));
    }

    private MovimentacaoService servicoEm(Instant agora) {
        RelogioDoArmazem relogio = new RelogioDoArmazem(Clock.fixed(agora, ZoneOffset.UTC),
                new ArmazemProperties(SAO_PAULO));
        return new MovimentacaoService(compartimentoRepository, ingredienteRepository, estoqueRepository,
                movimentacaoRepository, relogio);
    }

    private static MovimentacaoRequest entrada(String compartimento, Ingrediente ingrediente, String quantidade) {
        return new MovimentacaoRequest(TipoOperacao.ENTRADA, compartimento, ingrediente.getId(),
                new BigDecimal(quantidade), RESPONSAVEL);
    }

    private static MovimentacaoRequest saida(String compartimento, Ingrediente ingrediente, String quantidade) {
        return new MovimentacaoRequest(TipoOperacao.SAIDA, compartimento, ingrediente.getId(),
                new BigDecimal(quantidade), RESPONSAVEL);
    }

    // ---------- verificações ----------

    private static RegraDeNegocioException recusa(org.assertj.core.api.ThrowableAssert.ThrowingCallable acao) {
        RegraDeNegocioException erro = catchThrowableOfType(RegraDeNegocioException.class, acao);
        assertThat(erro).as("a operação deveria ter sido recusada").isNotNull();
        return erro;
    }

    /** Operação recusada não grava histórico, saldo nem estado do compartimento. */
    private void nadaFoiGravado() {
        verify(movimentacaoRepository, never()).save(any());
        verify(estoqueRepository, never()).save(any());
        verify(compartimentoRepository, never()).save(any());
    }

    private Movimentacao movimentacaoGravada() {
        ArgumentCaptor<Movimentacao> captor = ArgumentCaptor.forClass(Movimentacao.class);
        verify(movimentacaoRepository, times(1)).save(captor.capture());
        return captor.getValue();
    }

    private Estoque estoqueGravado() {
        ArgumentCaptor<Estoque> captor = ArgumentCaptor.forClass(Estoque.class);
        verify(estoqueRepository).save(captor.capture());
        return captor.getValue();
    }

    // ---------- objetos ----------

    private static Compartimento compartimento(String codigo, TipoIngrediente tipo, Instant ultimaMovimentacao) {
        Compartimento compartimento = new Compartimento(codigo, tipo, ultimaMovimentacao);
        ReflectionTestUtils.setField(compartimento, "id", (long) codigo.charAt(1) - '0');
        return compartimento;
    }

    private static Ingrediente ingrediente(Long id, String nome, TipoIngrediente tipo) {
        Ingrediente ingrediente = new Ingrediente(nome, tipo, ONTEM);
        ReflectionTestUtils.setField(ingrediente, "id", id);
        return ingrediente;
    }
}

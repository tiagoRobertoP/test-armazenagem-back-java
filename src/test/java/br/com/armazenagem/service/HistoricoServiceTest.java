package br.com.armazenagem.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import br.com.armazenagem.config.ArmazemProperties;
import br.com.armazenagem.config.RelogioDoArmazem;
import br.com.armazenagem.domain.Compartimento;
import br.com.armazenagem.domain.Ingrediente;
import br.com.armazenagem.domain.Movimentacao;
import br.com.armazenagem.domain.TipoIngrediente;
import br.com.armazenagem.domain.TipoOperacao;
import br.com.armazenagem.domain.Unidade;
import br.com.armazenagem.dto.FiltroMovimentacao;
import br.com.armazenagem.dto.MovimentacaoResponse;
import br.com.armazenagem.dto.PaginaResponse;
import br.com.armazenagem.exception.CodigoErro;
import br.com.armazenagem.exception.RegraDeNegocioException;
import br.com.armazenagem.repository.MovimentacaoRepository;

/**
 * Paginação, ordenação e validação dos parâmetros da consulta. O efeito de
 * cada filtro sobre os dados é conferido em {@code HistoricoIntegrationTest},
 * contra um banco de verdade.
 */
@ExtendWith(MockitoExtension.class)
@SuppressWarnings("unchecked")
class HistoricoServiceTest {

    private static final Instant AGORA = Instant.parse("2026-11-29T15:00:00Z");
    private static final FiltroMovimentacao SEM_FILTROS = FiltroMovimentacao.semFiltros();

    @Mock
    private MovimentacaoRepository movimentacaoRepository;

    private HistoricoService service;

    @BeforeEach
    void criarServico() {
        service = new HistoricoService(movimentacaoRepository, new RelogioDoArmazem(
                Clock.fixed(AGORA, ZoneOffset.UTC), new ArmazemProperties(ZoneId.of("America/Sao_Paulo"))));
    }

    // ---------- resposta ----------

    @Test
    void devolveAPaginaNoFormatoProprio() {
        Movimentacao entrada = movimentacao(7L);
        when(movimentacaoRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(entrada), PageRequest.of(1, 20), 21));

        PaginaResponse<MovimentacaoResponse> pagina = service.listar(SEM_FILTROS, 1, 20, null);

        assertThat(pagina.pagina()).isEqualTo(1);
        assertThat(pagina.tamanho()).isEqualTo(20);
        assertThat(pagina.totalElementos()).isEqualTo(21);
        assertThat(pagina.totalPaginas()).isEqualTo(2);
        assertThat(pagina.conteudo()).hasSize(1);

        MovimentacaoResponse item = pagina.conteudo().get(0);
        assertThat(item.id()).isEqualTo(7L);
        assertThat(item.dataHora()).isEqualTo(AGORA);
        assertThat(item.tipoOperacao()).isEqualTo(TipoOperacao.ENTRADA);
        assertThat(item.quantidade()).isEqualByComparingTo("250.5");
        assertThat(item.unidade()).isEqualTo(Unidade.KG);
        assertThat(item.tipoIngrediente()).isEqualTo(TipoIngrediente.SECO);
        assertThat(item.responsavel()).isEqualTo("Maria Silva");
        assertThat(item.compartimento()).isEqualTo("C1");
        assertThat(item.ingrediente().nome()).isEqualTo("Farinha de trigo");
    }

    @Test
    void consultaSemResultadosDevolvePaginaVazia() {
        dadoQueOBancoNaoTemMovimentacoes();

        PaginaResponse<MovimentacaoResponse> pagina = service.listar(SEM_FILTROS, 0, 20, null);

        assertThat(pagina.conteudo()).isEmpty();
        assertThat(pagina.totalElementos()).isZero();
        assertThat(pagina.totalPaginas()).isZero();
    }

    // ---------- paginação ----------

    @Test
    void repassaPaginaETamanho() {
        dadoQueOBancoNaoTemMovimentacoes();

        service.listar(SEM_FILTROS, 3, 50, null);

        Pageable paginacao = paginacaoUsada();
        assertThat(paginacao.getPageNumber()).isEqualTo(3);
        assertThat(paginacao.getPageSize()).isEqualTo(50);
    }

    @ParameterizedTest(name = "tamanho pedido {0}, usado {1}")
    @CsvSource({"1, 1", "100, 100", "101, 100", "5000, 100"})
    void tamanhoAcimaDoMaximoEReduzidoA100(int pedido, int usado) {
        dadoQueOBancoNaoTemMovimentacoes();

        service.listar(SEM_FILTROS, 0, pedido, null);

        assertThat(paginacaoUsada().getPageSize()).isEqualTo(usado);
    }

    @Test
    void paginaNegativaERecusada() {
        RegraDeNegocioException erro = recusa(() -> service.listar(SEM_FILTROS, -1, 20, null));

        assertThat(erro).hasMessage("A página não pode ser negativa.");
        verifyNoInteractions(movimentacaoRepository);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -5})
    void tamanhoMenorQueUmERecusado(int tamanho) {
        RegraDeNegocioException erro = recusa(() -> service.listar(SEM_FILTROS, 0, tamanho, null));

        assertThat(erro).hasMessage("O tamanho da página deve ser de pelo menos 1.");
        verifyNoInteractions(movimentacaoRepository);
    }

    // ---------- ordenação ----------

    @Test
    void semOrdenacaoInformadaVemDaMaisRecenteParaAMaisAntiga() {
        dadoQueOBancoNaoTemMovimentacoes();

        service.listar(SEM_FILTROS, 0, 20, null);

        assertThat(paginacaoUsada().getSort())
                .isEqualTo(Sort.by(Sort.Order.desc("dataHora"), Sort.Order.desc("id")));
    }

    @ParameterizedTest(name = "sort={0}")
    @CsvSource(delimiter = '|', value = {
            "dataHora,asc     | dataHora    | ASC",
            "dataHora,desc    | dataHora    | DESC",
            "quantidade,DESC  | quantidade  | DESC",
            "responsavel      | responsavel | ASC",
            " responsavel , asc | responsavel | ASC",
    })
    void ordenacaoInformadaEUsadaComOIdComoDesempate(String sort, String campo, Sort.Direction direcao) {
        dadoQueOBancoNaoTemMovimentacoes();

        service.listar(SEM_FILTROS, 0, 20, sort);

        assertThat(paginacaoUsada().getSort())
                .isEqualTo(Sort.by(new Sort.Order(direcao, campo), new Sort.Order(direcao, "id")));
    }

    @ParameterizedTest(name = "sort={0}")
    @ValueSource(strings = {"id,asc", "compartimento", "dataHora,cima", "dataHora,asc,desc", ",asc"})
    void ordenacaoInvalidaERecusada(String sort) {
        RegraDeNegocioException erro = recusa(() -> service.listar(SEM_FILTROS, 0, 20, sort));

        assertThat(erro).hasMessageContaining("A ordenação '" + sort + "' é inválida.");
        verifyNoInteractions(movimentacaoRepository);
    }

    // ---------- período ----------

    @Test
    void inicioDoPeriodoPosteriorAoFimERecusado() {
        FiltroMovimentacao filtro = new FiltroMovimentacao(null, null, null, null, null,
                LocalDate.of(2026, 11, 30), LocalDate.of(2026, 11, 29));

        RegraDeNegocioException erro = recusa(() -> service.listar(filtro, 0, 20, null));

        assertThat(erro).hasMessage("O início do período (2026-11-30) é posterior ao fim (2026-11-29).");
        verifyNoInteractions(movimentacaoRepository);
    }

    @Test
    void periodoDeUmDiaSoEAceito() {
        dadoQueOBancoNaoTemMovimentacoes();
        LocalDate dia = LocalDate.of(2026, 11, 29);

        service.listar(new FiltroMovimentacao(null, null, null, null, null, dia, dia), 0, 20, null);

        verify(movimentacaoRepository).findAll(any(Specification.class), any(Pageable.class));
    }

    // ---------- apoio ----------

    private void dadoQueOBancoNaoTemMovimentacoes() {
        // Como o banco devolve: página vazia, mas com a paginação pedida.
        when(movimentacaoRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenAnswer(chamada -> new PageImpl<Movimentacao>(List.of(), chamada.getArgument(1), 0));
    }

    private Pageable paginacaoUsada() {
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(movimentacaoRepository).findAll(any(Specification.class), captor.capture());
        return captor.getValue();
    }

    private static RegraDeNegocioException recusa(org.assertj.core.api.ThrowableAssert.ThrowingCallable acao) {
        RegraDeNegocioException erro = catchThrowableOfType(RegraDeNegocioException.class, acao);
        assertThat(erro).as("a consulta deveria ter sido recusada").isNotNull();
        assertThat(erro.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(erro.getCodigo()).isEqualTo(CodigoErro.DADOS_INVALIDOS);
        return erro;
    }

    private static Movimentacao movimentacao(Long id) {
        Ingrediente farinha = new Ingrediente("Farinha de trigo", TipoIngrediente.SECO, AGORA);
        ReflectionTestUtils.setField(farinha, "id", 1L);
        Compartimento c1 = new Compartimento("C1", TipoIngrediente.SECO, AGORA);
        Movimentacao movimentacao = new Movimentacao(AGORA, TipoOperacao.ENTRADA, new BigDecimal("250.500"),
                "Maria Silva", c1, farinha);
        ReflectionTestUtils.setField(movimentacao, "id", id);
        return movimentacao;
    }
}

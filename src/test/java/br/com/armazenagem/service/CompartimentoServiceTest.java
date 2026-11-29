package br.com.armazenagem.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import br.com.armazenagem.config.ArmazemProperties;
import br.com.armazenagem.config.RelogioDoArmazem;
import br.com.armazenagem.domain.Compartimento;
import br.com.armazenagem.domain.Estoque;
import br.com.armazenagem.domain.Ingrediente;
import br.com.armazenagem.domain.TipoIngrediente;
import br.com.armazenagem.domain.Unidade;
import br.com.armazenagem.dto.CompartimentoResponse;
import br.com.armazenagem.dto.ItemEstoqueResponse;
import br.com.armazenagem.exception.NaoEncontradoException;
import br.com.armazenagem.repository.CompartimentoRepository;
import br.com.armazenagem.repository.EstoqueRepository;

@ExtendWith(MockitoExtension.class)
class CompartimentoServiceTest {

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");

    /** 29/11/2026, 12:00 em São Paulo. */
    private static final Instant MEIO_DIA_DE_HOJE = Instant.parse("2026-11-29T15:00:00Z");

    @Mock
    private CompartimentoRepository compartimentoRepository;

    @Mock
    private EstoqueRepository estoqueRepository;

    @Test
    void compartimentoNuncaUsadoNaoTemTipoNemCapacidade() {
        Compartimento c1 = compartimento(1L, "C1", null, null);
        when(compartimentoRepository.findByCodigo("C1")).thenReturn(Optional.of(c1));
        when(estoqueRepository.findComSaldoPorCompartimento(c1)).thenReturn(List.of());

        CompartimentoResponse resposta = servicoEm(MEIO_DIA_DE_HOJE).buscar("C1");

        assertThat(resposta.codigo()).isEqualTo("C1");
        assertThat(resposta.vazio()).isTrue();
        assertThat(resposta.tipoAtual()).isNull();
        assertThat(resposta.unidade()).isNull();
        assertThat(resposta.capacidadeMaxima()).isNull();
        assertThat(resposta.quantidadeDisponivel()).isNull();
        assertThat(resposta.quantidadeOcupada()).isEqualByComparingTo("0");
        assertThat(resposta.trocaDeTipoLiberadaEm()).isNull();
        assertThat(resposta.itens()).isEmpty();
    }

    @Test
    void compartimentoOcupadoSomaOsSaldosDosIngredientes() {
        Compartimento c1 = compartimento(1L, "C1", TipoIngrediente.SECO, MEIO_DIA_DE_HOJE);
        when(compartimentoRepository.findByCodigo("C1")).thenReturn(Optional.of(c1));
        when(estoqueRepository.findComSaldoPorCompartimento(c1)).thenReturn(List.of(
                saldo(c1, ingrediente(10L, "Açúcar", TipoIngrediente.SECO), "100.500"),
                saldo(c1, ingrediente(11L, "Farinha de trigo", TipoIngrediente.SECO), "250.000")));

        CompartimentoResponse resposta = servicoEm(MEIO_DIA_DE_HOJE).buscar("C1");

        assertThat(resposta.vazio()).isFalse();
        assertThat(resposta.tipoAtual()).isEqualTo(TipoIngrediente.SECO);
        assertThat(resposta.unidade()).isEqualTo(Unidade.KG);
        assertThat(resposta.capacidadeMaxima()).isEqualByComparingTo("600");
        assertThat(resposta.quantidadeOcupada()).isEqualByComparingTo("350.5");
        assertThat(resposta.quantidadeDisponivel()).isEqualByComparingTo("249.5");
        assertThat(resposta.trocaDeTipoLiberadaEm()).isNull();
        assertThat(resposta.itens()).containsExactly(
                new ItemEstoqueResponse(10L, "Açúcar", new BigDecimal("100.500")),
                new ItemEstoqueResponse(11L, "Farinha de trigo", new BigDecimal("250.000")));
    }

    @Test
    void capacidadeSegueOTipoArmazenado() {
        Compartimento c2 = compartimento(2L, "C2", TipoIngrediente.LIQUIDO, MEIO_DIA_DE_HOJE);
        when(compartimentoRepository.findByCodigo("C2")).thenReturn(Optional.of(c2));
        when(estoqueRepository.findComSaldoPorCompartimento(c2)).thenReturn(List.of(
                saldo(c2, ingrediente(20L, "Leite", TipoIngrediente.LIQUIDO), "120.000")));

        CompartimentoResponse resposta = servicoEm(MEIO_DIA_DE_HOJE).buscar("C2");

        assertThat(resposta.unidade()).isEqualTo(Unidade.L);
        assertThat(resposta.capacidadeMaxima()).isEqualByComparingTo("500");
        assertThat(resposta.quantidadeDisponivel()).isEqualByComparingTo("380");
    }

    @Test
    void esvaziadoHojeContinuaPresoAoTipoAteAmanha() {
        Instant saidaHojeCedo = Instant.parse("2026-11-29T11:00:00Z"); // 08:00 em São Paulo
        Compartimento c1 = compartimento(1L, "C1", TipoIngrediente.SECO, saidaHojeCedo);
        when(compartimentoRepository.findByCodigo("C1")).thenReturn(Optional.of(c1));
        when(estoqueRepository.findComSaldoPorCompartimento(c1)).thenReturn(List.of());

        CompartimentoResponse resposta = servicoEm(MEIO_DIA_DE_HOJE).buscar("C1");

        assertThat(resposta.vazio()).isTrue();
        assertThat(resposta.tipoAtual()).isEqualTo(TipoIngrediente.SECO);
        assertThat(resposta.capacidadeMaxima()).isEqualByComparingTo("600");
        assertThat(resposta.quantidadeDisponivel()).isEqualByComparingTo("600");
        assertThat(resposta.trocaDeTipoLiberadaEm()).isEqualTo(LocalDate.of(2026, 11, 30));
    }

    @Test
    void esvaziadoOntemVoltaAFicarLivre() {
        Instant saidaOntem = Instant.parse("2026-11-28T18:00:00Z"); // 15:00 de ontem em São Paulo
        Compartimento c1 = compartimento(1L, "C1", TipoIngrediente.SECO, saidaOntem);
        when(compartimentoRepository.findByCodigo("C1")).thenReturn(Optional.of(c1));
        when(estoqueRepository.findComSaldoPorCompartimento(c1)).thenReturn(List.of());

        CompartimentoResponse resposta = servicoEm(MEIO_DIA_DE_HOJE).buscar("C1");

        assertThat(resposta.vazio()).isTrue();
        assertThat(resposta.tipoAtual()).isNull();
        assertThat(resposta.capacidadeMaxima()).isNull();
        assertThat(resposta.trocaDeTipoLiberadaEm()).isNull();
    }

    @Test
    void oDiaEContadoNoFusoDoArmazemENaoEmUtc() {
        // Saída às 23:30 de 28/11 em São Paulo, que em UTC já é 29/11.
        Instant saidaOntemANoite = Instant.parse("2026-11-29T02:30:00Z");
        Compartimento c1 = compartimento(1L, "C1", TipoIngrediente.SECO, saidaOntemANoite);
        when(compartimentoRepository.findByCodigo("C1")).thenReturn(Optional.of(c1));
        when(estoqueRepository.findComSaldoPorCompartimento(c1)).thenReturn(List.of());

        CompartimentoResponse resposta = servicoEm(MEIO_DIA_DE_HOJE).buscar("C1");

        assertThat(resposta.tipoAtual()).isNull();
        assertThat(resposta.trocaDeTipoLiberadaEm()).isNull();
    }

    @Test
    void aNoiteOBloqueioAindaValeMesmoQueEmUtcJaSejaOutroDia() {
        // Agora são 22:00 de 29/11 em São Paulo, 01:00 de 30/11 em UTC.
        Instant dezDaNoite = Instant.parse("2026-11-30T01:00:00Z");
        Compartimento c1 = compartimento(1L, "C1", TipoIngrediente.SECO, MEIO_DIA_DE_HOJE);
        when(compartimentoRepository.findByCodigo("C1")).thenReturn(Optional.of(c1));
        when(estoqueRepository.findComSaldoPorCompartimento(c1)).thenReturn(List.of());

        CompartimentoResponse resposta = servicoEm(dezDaNoite).buscar("C1");

        assertThat(resposta.tipoAtual()).isEqualTo(TipoIngrediente.SECO);
        assertThat(resposta.trocaDeTipoLiberadaEm()).isEqualTo(LocalDate.of(2026, 11, 30));
    }

    @Test
    void buscaAceitaCodigoEmMinusculasEComEspacos() {
        Compartimento c3 = compartimento(3L, "C3", null, null);
        when(compartimentoRepository.findByCodigo("C3")).thenReturn(Optional.of(c3));
        when(estoqueRepository.findComSaldoPorCompartimento(c3)).thenReturn(List.of());

        assertThat(servicoEm(MEIO_DIA_DE_HOJE).buscar(" c3 ").codigo()).isEqualTo("C3");
    }

    @Test
    void buscaDeCodigoInexistenteNaoEncontra() {
        when(compartimentoRepository.findByCodigo("C9")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicoEm(MEIO_DIA_DE_HOJE).buscar("C9"))
                .isInstanceOf(NaoEncontradoException.class)
                .hasMessageContaining("C9");
    }

    @Test
    void listaDistribuiOsSaldosPeloCompartimentoCerto() {
        Compartimento c1 = compartimento(1L, "C1", TipoIngrediente.SECO, MEIO_DIA_DE_HOJE);
        Compartimento c2 = compartimento(2L, "C2", TipoIngrediente.LIQUIDO, MEIO_DIA_DE_HOJE);
        Compartimento c3 = compartimento(3L, "C3", null, null);
        when(compartimentoRepository.findAllByOrderByCodigoAsc()).thenReturn(List.of(c1, c2, c3));
        when(estoqueRepository.findAllComSaldo()).thenReturn(List.of(
                saldo(c1, ingrediente(10L, "Açúcar", TipoIngrediente.SECO), "100.000"),
                saldo(c1, ingrediente(11L, "Farinha de trigo", TipoIngrediente.SECO), "50.000"),
                saldo(c2, ingrediente(20L, "Leite", TipoIngrediente.LIQUIDO), "300.000")));

        List<CompartimentoResponse> resposta = servicoEm(MEIO_DIA_DE_HOJE).listar();

        assertThat(resposta).extracting(CompartimentoResponse::codigo).containsExactly("C1", "C2", "C3");
        assertThat(resposta.get(0).quantidadeOcupada()).isEqualByComparingTo("150");
        assertThat(resposta.get(0).itens()).extracting(ItemEstoqueResponse::nome)
                .containsExactly("Açúcar", "Farinha de trigo");
        assertThat(resposta.get(1).quantidadeOcupada()).isEqualByComparingTo("300");
        assertThat(resposta.get(2).vazio()).isTrue();
        assertThat(resposta.get(2).itens()).isEmpty();
    }

    private CompartimentoService servicoEm(Instant agora) {
        return new CompartimentoService(compartimentoRepository, estoqueRepository,
                new RelogioDoArmazem(Clock.fixed(agora, ZoneOffset.UTC), new ArmazemProperties(SAO_PAULO)));
    }

    private static Compartimento compartimento(Long id, String codigo, TipoIngrediente tipo, Instant ultimaMovimentacao) {
        Compartimento compartimento = new Compartimento(codigo, tipo, ultimaMovimentacao);
        ReflectionTestUtils.setField(compartimento, "id", id);
        return compartimento;
    }

    private static Ingrediente ingrediente(Long id, String nome, TipoIngrediente tipo) {
        Ingrediente ingrediente = new Ingrediente(nome, tipo, MEIO_DIA_DE_HOJE);
        ReflectionTestUtils.setField(ingrediente, "id", id);
        return ingrediente;
    }

    private static Estoque saldo(Compartimento compartimento, Ingrediente ingrediente, String quantidade) {
        return new Estoque(compartimento, ingrediente, new BigDecimal(quantidade));
    }
}

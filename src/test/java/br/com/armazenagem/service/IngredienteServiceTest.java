package br.com.armazenagem.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import br.com.armazenagem.config.ArmazemProperties;
import br.com.armazenagem.config.RelogioDoArmazem;
import br.com.armazenagem.domain.Ingrediente;
import br.com.armazenagem.domain.TipoIngrediente;
import br.com.armazenagem.domain.Unidade;
import br.com.armazenagem.dto.IngredienteRequest;
import br.com.armazenagem.dto.IngredienteResponse;
import br.com.armazenagem.exception.CodigoErro;
import br.com.armazenagem.exception.NaoEncontradoException;
import br.com.armazenagem.exception.RegraDeNegocioException;
import br.com.armazenagem.repository.IngredienteRepository;
import br.com.armazenagem.repository.MovimentacaoRepository;

@ExtendWith(MockitoExtension.class)
class IngredienteServiceTest {

    private static final Instant CRIACAO = Instant.parse("2026-11-20T10:00:00Z");
    private static final Instant AGORA = Instant.parse("2026-11-29T15:00:00Z");

    @Mock
    private IngredienteRepository ingredienteRepository;

    @Mock
    private MovimentacaoRepository movimentacaoRepository;

    private IngredienteService service;

    @BeforeEach
    void criarServico() {
        RelogioDoArmazem relogio = new RelogioDoArmazem(Clock.fixed(AGORA, ZoneOffset.UTC),
                new ArmazemProperties(ZoneId.of("America/Sao_Paulo")));
        service = new IngredienteService(ingredienteRepository, movimentacaoRepository, relogio);
    }

    // ---------- cadastrar ----------

    @Test
    void cadastraIngredienteValido() {
        when(ingredienteRepository.existsByNomeIgnoreCase("Farinha de trigo")).thenReturn(false);
        when(ingredienteRepository.saveAndFlush(any(Ingrediente.class))).thenAnswer(inv -> inv.getArgument(0));

        IngredienteResponse resposta = service.cadastrar(
                new IngredienteRequest("  Farinha de trigo  ", TipoIngrediente.SECO));

        assertThat(resposta.nome()).isEqualTo("Farinha de trigo");
        assertThat(resposta.tipo()).isEqualTo(TipoIngrediente.SECO);
        assertThat(resposta.unidade()).isEqualTo(Unidade.KG);
        assertThat(resposta.criadoEm()).isEqualTo(AGORA);
        assertThat(resposta.atualizadoEm()).isEqualTo(AGORA);
    }

    @Test
    void recusaCadastroComNomeJaExistente() {
        when(ingredienteRepository.existsByNomeIgnoreCase("Leite")).thenReturn(true);

        RegraDeNegocioException erro = catchThrowableOfType(RegraDeNegocioException.class,
                () -> service.cadastrar(new IngredienteRequest("Leite", TipoIngrediente.LIQUIDO)));

        assertThat(erro.getStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(erro.getCodigo()).isEqualTo(CodigoErro.INGREDIENTE_DUPLICADO);
        assertThat(erro).hasMessage("Já existe um ingrediente com o nome 'Leite'.");
        verify(ingredienteRepository, never()).saveAndFlush(any());
    }

    @Test
    void trataComoDuplicadoQuandoOBancoRecusaPorUnicidade() {
        // Dois cadastros simultâneos passam pela verificação; o banco barra o segundo.
        when(ingredienteRepository.existsByNomeIgnoreCase("Leite")).thenReturn(false);
        when(ingredienteRepository.saveAndFlush(any(Ingrediente.class)))
                .thenThrow(new DataIntegrityViolationException("uk_ingrediente_nome"));

        RegraDeNegocioException erro = catchThrowableOfType(RegraDeNegocioException.class,
                () -> service.cadastrar(new IngredienteRequest("Leite", TipoIngrediente.LIQUIDO)));

        assertThat(erro.getCodigo()).isEqualTo(CodigoErro.INGREDIENTE_DUPLICADO);
    }

    // ---------- listar e buscar ----------

    @Test
    @SuppressWarnings("unchecked")
    void listaOrdenandoPorNome() {
        when(ingredienteRepository.findAll(any(Specification.class), any(Sort.class)))
                .thenReturn(List.of(existente(1L, "Açúcar", TipoIngrediente.SECO),
                        existente(2L, "Leite", TipoIngrediente.LIQUIDO)));

        List<IngredienteResponse> resposta = service.listar(null, null);

        assertThat(resposta).extracting(IngredienteResponse::nome).containsExactly("Açúcar", "Leite");
        ArgumentCaptor<Sort> ordem = ArgumentCaptor.forClass(Sort.class);
        verify(ingredienteRepository).findAll(any(Specification.class), ordem.capture());
        assertThat(ordem.getValue()).isEqualTo(Sort.by("nome"));
    }

    @Test
    void buscaPorId() {
        when(ingredienteRepository.findById(1L))
                .thenReturn(Optional.of(existente(1L, "Leite", TipoIngrediente.LIQUIDO)));

        IngredienteResponse resposta = service.buscar(1L);

        assertThat(resposta.id()).isEqualTo(1L);
        assertThat(resposta.nome()).isEqualTo("Leite");
        assertThat(resposta.unidade()).isEqualTo(Unidade.L);
    }

    @Test
    void buscaDeIdInexistenteNaoEncontra() {
        when(ingredienteRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.buscar(99L))
                .isInstanceOf(NaoEncontradoException.class)
                .hasMessage("Ingrediente 99 não encontrado.");
    }

    // ---------- alterar ----------

    @Test
    void alteraNomeETipoDeIngredienteSemMovimentacoes() {
        when(ingredienteRepository.findById(1L))
                .thenReturn(Optional.of(existente(1L, "Leite", TipoIngrediente.LIQUIDO)));
        when(ingredienteRepository.existsByNomeIgnoreCaseAndIdNot("Leite integral", 1L)).thenReturn(false);
        when(movimentacaoRepository.existsByIngredienteId(1L)).thenReturn(false);
        when(ingredienteRepository.saveAndFlush(any(Ingrediente.class))).thenAnswer(inv -> inv.getArgument(0));

        IngredienteResponse resposta = service.alterar(1L,
                new IngredienteRequest("Leite integral", TipoIngrediente.REFRIGERADO));

        assertThat(resposta.nome()).isEqualTo("Leite integral");
        assertThat(resposta.tipo()).isEqualTo(TipoIngrediente.REFRIGERADO);
        assertThat(resposta.criadoEm()).isEqualTo(CRIACAO);
        assertThat(resposta.atualizadoEm()).isEqualTo(AGORA);
    }

    @Test
    void alteraSoONomeMesmoComMovimentacoes() {
        when(ingredienteRepository.findById(1L))
                .thenReturn(Optional.of(existente(1L, "Leite", TipoIngrediente.LIQUIDO)));
        when(ingredienteRepository.existsByNomeIgnoreCaseAndIdNot("Leite integral", 1L)).thenReturn(false);
        when(ingredienteRepository.saveAndFlush(any(Ingrediente.class))).thenAnswer(inv -> inv.getArgument(0));

        IngredienteResponse resposta = service.alterar(1L,
                new IngredienteRequest("Leite integral", TipoIngrediente.LIQUIDO));

        assertThat(resposta.nome()).isEqualTo("Leite integral");
        // Com o tipo inalterado, nem é preciso consultar as movimentações.
        verify(movimentacaoRepository, never()).existsByIngredienteId(any());
    }

    @Test
    void recusaTrocaDeTipoDeIngredienteComMovimentacoes() {
        when(ingredienteRepository.findById(1L))
                .thenReturn(Optional.of(existente(1L, "Leite", TipoIngrediente.LIQUIDO)));
        when(ingredienteRepository.existsByNomeIgnoreCaseAndIdNot("Leite", 1L)).thenReturn(false);
        when(movimentacaoRepository.existsByIngredienteId(1L)).thenReturn(true);

        RegraDeNegocioException erro = catchThrowableOfType(RegraDeNegocioException.class,
                () -> service.alterar(1L, new IngredienteRequest("Leite", TipoIngrediente.REFRIGERADO)));

        assertThat(erro.getStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(erro.getCodigo()).isEqualTo(CodigoErro.INGREDIENTE_EM_USO);
        verify(ingredienteRepository, never()).saveAndFlush(any());
    }

    @Test
    void recusaAlteracaoParaNomeDeOutroIngrediente() {
        when(ingredienteRepository.findById(1L))
                .thenReturn(Optional.of(existente(1L, "Leite", TipoIngrediente.LIQUIDO)));
        when(ingredienteRepository.existsByNomeIgnoreCaseAndIdNot("Açúcar", 1L)).thenReturn(true);

        RegraDeNegocioException erro = catchThrowableOfType(RegraDeNegocioException.class,
                () -> service.alterar(1L, new IngredienteRequest("Açúcar", TipoIngrediente.LIQUIDO)));

        assertThat(erro.getCodigo()).isEqualTo(CodigoErro.INGREDIENTE_DUPLICADO);
        verify(ingredienteRepository, never()).saveAndFlush(any());
    }

    @Test
    void alteracaoDeIdInexistenteNaoEncontra() {
        when(ingredienteRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.alterar(99L, new IngredienteRequest("Leite", TipoIngrediente.LIQUIDO)))
                .isInstanceOf(NaoEncontradoException.class);
    }

    // ---------- excluir ----------

    @Test
    void excluiIngredienteSemMovimentacoes() {
        Ingrediente leite = existente(1L, "Leite", TipoIngrediente.LIQUIDO);
        when(ingredienteRepository.findById(1L)).thenReturn(Optional.of(leite));
        when(movimentacaoRepository.existsByIngredienteId(1L)).thenReturn(false);

        service.excluir(1L);

        verify(ingredienteRepository).delete(leite);
    }

    @Test
    void recusaExclusaoDeIngredienteComMovimentacoes() {
        when(ingredienteRepository.findById(1L))
                .thenReturn(Optional.of(existente(1L, "Leite", TipoIngrediente.LIQUIDO)));
        when(movimentacaoRepository.existsByIngredienteId(1L)).thenReturn(true);

        RegraDeNegocioException erro = catchThrowableOfType(RegraDeNegocioException.class,
                () -> service.excluir(1L));

        assertThat(erro.getStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(erro.getCodigo()).isEqualTo(CodigoErro.INGREDIENTE_EM_USO);
        verify(ingredienteRepository, never()).delete(any(Ingrediente.class));
    }

    @Test
    void exclusaoDeIdInexistenteNaoEncontra() {
        when(ingredienteRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.excluir(99L)).isInstanceOf(NaoEncontradoException.class);
    }

    private static Ingrediente existente(Long id, String nome, TipoIngrediente tipo) {
        Ingrediente ingrediente = new Ingrediente(nome, tipo, CRIACAO);
        ReflectionTestUtils.setField(ingrediente, "id", id);
        return ingrediente;
    }
}

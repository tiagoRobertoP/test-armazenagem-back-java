package br.com.armazenagem.controller;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import br.com.armazenagem.domain.TipoIngrediente;
import br.com.armazenagem.domain.TipoOperacao;
import br.com.armazenagem.domain.Unidade;
import br.com.armazenagem.dto.FiltroMovimentacao;
import br.com.armazenagem.dto.MovimentacaoRequest;
import br.com.armazenagem.dto.MovimentacaoResponse;
import br.com.armazenagem.dto.MovimentacaoResponse.IngredienteResumo;
import br.com.armazenagem.dto.PaginaResponse;
import br.com.armazenagem.exception.CodigoErro;
import br.com.armazenagem.exception.NaoEncontradoException;
import br.com.armazenagem.exception.RegraDeNegocioException;
import br.com.armazenagem.service.HistoricoService;
import br.com.armazenagem.service.MovimentacaoService;

@WebMvcTest(MovimentacaoController.class)
class MovimentacaoControllerTest {

    private static final String URL = "/api/v1/movimentacoes";

    private static final String ENTRADA_VALIDA = """
            {
              "tipoOperacao": "ENTRADA",
              "compartimento": "C1",
              "ingredienteId": 1,
              "quantidade": 250.5,
              "responsavel": "Maria Silva"
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MovimentacaoService movimentacaoService;

    @MockitoBean
    private HistoricoService historicoService;

    // ---------- sucesso ----------

    @Test
    void movimentacaoAceitaRetorna201ComORegistroDoHistorico() throws Exception {
        when(movimentacaoService.registrar(any())).thenReturn(new MovimentacaoResponse(
                7L, Instant.parse("2026-11-29T15:00:00Z"), TipoOperacao.ENTRADA, new BigDecimal("250.500"),
                Unidade.KG, TipoIngrediente.SECO, "Maria Silva", "C1",
                new IngredienteResumo(1L, "Farinha de trigo")));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(ENTRADA_VALIDA))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.dataHora").value("2026-11-29T15:00:00Z"))
                .andExpect(jsonPath("$.tipoOperacao").value("ENTRADA"))
                .andExpect(jsonPath("$.quantidade").value(250.5))
                .andExpect(jsonPath("$.unidade").value("KG"))
                .andExpect(jsonPath("$.tipoIngrediente").value("SECO"))
                .andExpect(jsonPath("$.responsavel").value("Maria Silva"))
                .andExpect(jsonPath("$.compartimento").value("C1"))
                .andExpect(jsonPath("$.ingrediente.id").value(1))
                .andExpect(jsonPath("$.ingrediente.nome").value("Farinha de trigo"));

        verify(movimentacaoService).registrar(new MovimentacaoRequest(
                TipoOperacao.ENTRADA, "C1", 1L, new BigDecimal("250.5"), "Maria Silva"));
    }

    // ---------- validação da requisição ----------

    @Test
    void corpoVazioRetorna400ApontandoTodosOsCampos() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos", hasSize(5)))
                .andExpect(jsonPath("$.campos[*].campo", containsInAnyOrder(
                        "tipoOperacao", "compartimento", "ingredienteId", "quantidade", "responsavel")));

        verifyNoInteractions(movimentacaoService);
    }

    @ParameterizedTest(name = "quantidade {0}: {1}")
    @CsvSource(delimiter = '|', value = {
            "0        | A quantidade deve ser maior que zero.",
            "-5       | A quantidade deve ser maior que zero.",
            "1.0005   | A quantidade deve ter no máximo 7 dígitos inteiros e 3 casas decimais.",
            "12345678 | A quantidade deve ter no máximo 7 dígitos inteiros e 3 casas decimais.",
    })
    void quantidadeInvalidaRetorna400(String quantidade, String mensagem) throws Exception {
        String corpo = ENTRADA_VALIDA.replace("250.5", quantidade);

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos", hasSize(1)))
                .andExpect(jsonPath("$.campos[0].campo").value("quantidade"))
                .andExpect(jsonPath("$.campos[0].mensagem").value(mensagem));

        verifyNoInteractions(movimentacaoService);
    }

    @Test
    void quantidadeNaoNumericaRetorna400() throws Exception {
        String corpo = ENTRADA_VALIDA.replace("250.5", "\"muito\"");

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
                .andExpect(jsonPath("$.detail").value("O valor 'muito' é inválido para o campo 'quantidade'."));
    }

    @Test
    void responsavelEmBrancoRetorna400() throws Exception {
        String corpo = ENTRADA_VALIDA.replace("Maria Silva", "   ");

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[0].campo").value("responsavel"))
                .andExpect(jsonPath("$.campos[0].mensagem").value("O responsável é obrigatório."));
    }

    @Test
    void responsavelComMaisDe100CaracteresRetorna400() throws Exception {
        String corpo = ENTRADA_VALIDA.replace("Maria Silva", "a".repeat(101));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[0].campo").value("responsavel"))
                .andExpect(jsonPath("$.campos[0].mensagem").value("O responsável deve ter no máximo 100 caracteres."));
    }

    @Test
    void tipoDeOperacaoInexistenteRetorna400ComOsValoresAceitos() throws Exception {
        String corpo = ENTRADA_VALIDA.replace("ENTRADA", "TRANSFERENCIA");

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
                .andExpect(jsonPath("$.detail").value(
                        "O valor 'TRANSFERENCIA' é inválido para o campo 'tipoOperacao'. "
                                + "Valores aceitos: ENTRADA, SAIDA."));
    }

    // ---------- erros de negócio ----------

    @ParameterizedTest
    @EnumSource(value = CodigoErro.class, names = {
            "TIPO_INCOMPATIVEL", "TROCA_DE_TIPO_NO_MESMO_DIA", "CAPACIDADE_EXCEDIDA", "ESTOQUE_INSUFICIENTE"})
    void recusaPorRegraDeArmazenamentoRetorna400ComCodigoEMensagem(CodigoErro codigo) throws Exception {
        when(movimentacaoService.registrar(any())).thenThrow(
                new RegraDeNegocioException(HttpStatus.BAD_REQUEST, codigo, "Mensagem da regra."));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(ENTRADA_VALIDA))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Bad Request"))
                .andExpect(jsonPath("$.codigo").value(codigo.name()))
                .andExpect(jsonPath("$.detail").value("Mensagem da regra."))
                .andExpect(jsonPath("$.instance").value(URL));
    }

    @Test
    void compartimentoOuIngredienteInexistenteRetorna404() throws Exception {
        when(movimentacaoService.registrar(any())).thenThrow(NaoEncontradoException.compartimento("C9"));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(ENTRADA_VALIDA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));
    }

    // ---------- consulta do histórico ----------

    @Test
    void consultaSemParametrosUsaPaginaZeroEVinteItens() throws Exception {
        when(historicoService.listar(FiltroMovimentacao.semFiltros(), 0, 20, null))
                .thenReturn(new PaginaResponse<>(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo", hasSize(0)))
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.tamanho").value(20))
                .andExpect(jsonPath("$.totalElementos").value(0))
                .andExpect(jsonPath("$.totalPaginas").value(0));
    }

    @Test
    void consultaRepassaTodosOsFiltrosEDevolveAPagina() throws Exception {
        FiltroMovimentacao filtro = new FiltroMovimentacao("C1", 1L, TipoIngrediente.SECO, TipoOperacao.SAIDA,
                "maria", LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));
        MovimentacaoResponse item = new MovimentacaoResponse(
                7L, Instant.parse("2026-11-29T15:00:00Z"), TipoOperacao.SAIDA, new BigDecimal("40.000"),
                Unidade.KG, TipoIngrediente.SECO, "Maria Silva", "C1",
                new IngredienteResumo(1L, "Farinha de trigo"));
        when(historicoService.listar(filtro, 2, 10, "dataHora,asc"))
                .thenReturn(new PaginaResponse<>(List.of(item), 2, 10, 21, 3));

        mockMvc.perform(get(URL)
                        .param("compartimento", "C1")
                        .param("ingredienteId", "1")
                        .param("tipoIngrediente", "SECO")
                        .param("tipoOperacao", "SAIDA")
                        .param("responsavel", "maria")
                        .param("de", "2026-11-01")
                        .param("ate", "2026-11-30")
                        .param("page", "2")
                        .param("size", "10")
                        .param("sort", "dataHora,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagina").value(2))
                .andExpect(jsonPath("$.tamanho").value(10))
                .andExpect(jsonPath("$.totalElementos").value(21))
                .andExpect(jsonPath("$.totalPaginas").value(3))
                .andExpect(jsonPath("$.conteudo", hasSize(1)))
                .andExpect(jsonPath("$.conteudo[0].id").value(7))
                .andExpect(jsonPath("$.conteudo[0].dataHora").value("2026-11-29T15:00:00Z"))
                .andExpect(jsonPath("$.conteudo[0].tipoOperacao").value("SAIDA"))
                .andExpect(jsonPath("$.conteudo[0].quantidade").value(40.0))
                .andExpect(jsonPath("$.conteudo[0].unidade").value("KG"))
                .andExpect(jsonPath("$.conteudo[0].tipoIngrediente").value("SECO"))
                .andExpect(jsonPath("$.conteudo[0].responsavel").value("Maria Silva"))
                .andExpect(jsonPath("$.conteudo[0].compartimento").value("C1"))
                .andExpect(jsonPath("$.conteudo[0].ingrediente.nome").value("Farinha de trigo"));
    }

    @ParameterizedTest(name = "{0}={1}")
    @CsvSource(delimiter = '|', value = {
            "de              | 29/11/2026 | O valor '29/11/2026' é inválido para o parâmetro 'de'. Use o formato AAAA-MM-DD.",
            "ate             | ontem      | O valor 'ontem' é inválido para o parâmetro 'ate'. Use o formato AAAA-MM-DD.",
            "tipoOperacao    | COMPRA     | O valor 'COMPRA' é inválido para o parâmetro 'tipoOperacao'. Valores aceitos: ENTRADA, SAIDA.",
            "tipoIngrediente | GASOSO     | O valor 'GASOSO' é inválido para o parâmetro 'tipoIngrediente'. Valores aceitos: SECO, LIQUIDO, REFRIGERADO.",
            "ingredienteId   | abc        | O valor 'abc' é inválido para o parâmetro 'ingredienteId'.",
            "page            | dois       | O valor 'dois' é inválido para o parâmetro 'page'.",
    })
    void parametroDeConsultaInvalidoRetorna400(String parametro, String valor, String mensagem) throws Exception {
        mockMvc.perform(get(URL).param(parametro, valor))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
                .andExpect(jsonPath("$.detail").value(mensagem));

        verifyNoInteractions(historicoService);
    }

    @Test
    void recusaDoServicoDeConsultaRetorna400() throws Exception {
        when(historicoService.listar(any(), anyInt(), anyInt(), any())).thenThrow(new RegraDeNegocioException(
                HttpStatus.BAD_REQUEST, CodigoErro.DADOS_INVALIDOS, "A página não pode ser negativa."));

        mockMvc.perform(get(URL).param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
                .andExpect(jsonPath("$.detail").value("A página não pode ser negativa."));
    }

    // ---------- o histórico é imutável ----------

    @Test
    void naoHaAlteracaoNemExclusaoDeMovimentacao() throws Exception {
        mockMvc.perform(put(URL + "/1").contentType(MediaType.APPLICATION_JSON).content(ENTRADA_VALIDA))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete(URL + "/1"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete(URL))
                .andExpect(status().isMethodNotAllowed());

        verifyNoInteractions(movimentacaoService);
    }
}

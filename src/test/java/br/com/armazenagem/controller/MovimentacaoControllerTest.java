package br.com.armazenagem.controller;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;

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
import br.com.armazenagem.dto.MovimentacaoRequest;
import br.com.armazenagem.dto.MovimentacaoResponse;
import br.com.armazenagem.dto.MovimentacaoResponse.IngredienteResumo;
import br.com.armazenagem.exception.CodigoErro;
import br.com.armazenagem.exception.NaoEncontradoException;
import br.com.armazenagem.exception.RegraDeNegocioException;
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

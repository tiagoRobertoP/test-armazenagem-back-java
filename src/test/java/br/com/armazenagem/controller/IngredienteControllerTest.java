package br.com.armazenagem.controller;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import br.com.armazenagem.domain.TipoIngrediente;
import br.com.armazenagem.domain.Unidade;
import br.com.armazenagem.dto.IngredienteRequest;
import br.com.armazenagem.dto.IngredienteResponse;
import br.com.armazenagem.exception.CodigoErro;
import br.com.armazenagem.exception.NaoEncontradoException;
import br.com.armazenagem.exception.RegraDeNegocioException;
import br.com.armazenagem.service.IngredienteService;

@WebMvcTest(IngredienteController.class)
class IngredienteControllerTest {

    private static final String URL = "/api/v1/ingredientes";
    private static final Instant AGORA = Instant.parse("2026-11-29T15:00:00Z");
    private static final IngredienteResponse FARINHA =
            new IngredienteResponse(1L, "Farinha de trigo", TipoIngrediente.SECO, Unidade.KG, AGORA, AGORA);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IngredienteService ingredienteService;

    // ---------- sucesso ----------

    @Test
    void cadastroRetorna201ComOEnderecoDoNovoIngrediente() throws Exception {
        when(ingredienteService.cadastrar(new IngredienteRequest("Farinha de trigo", TipoIngrediente.SECO)))
                .thenReturn(FARINHA);

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("""
                        {"nome": "Farinha de trigo", "tipo": "SECO"}
                        """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith(URL + "/1")))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nome").value("Farinha de trigo"))
                .andExpect(jsonPath("$.tipo").value("SECO"))
                .andExpect(jsonPath("$.unidade").value("KG"))
                .andExpect(jsonPath("$.criadoEm").value("2026-11-29T15:00:00Z"));
    }

    @Test
    void listagemRepassaOsFiltros() throws Exception {
        when(ingredienteService.listar("far", TipoIngrediente.SECO)).thenReturn(List.of(FARINHA));

        mockMvc.perform(get(URL).param("nome", "far").param("tipo", "SECO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].nome").value("Farinha de trigo"));
    }

    @Test
    void listagemSemFiltros() throws Exception {
        when(ingredienteService.listar(null, null)).thenReturn(List.of());

        mockMvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void buscaPorId() throws Exception {
        when(ingredienteService.buscar(1L)).thenReturn(FARINHA);

        mockMvc.perform(get(URL + "/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void alteracaoRetorna200() throws Exception {
        when(ingredienteService.alterar(eq(1L), any(IngredienteRequest.class))).thenReturn(FARINHA);

        mockMvc.perform(put(URL + "/1").contentType(MediaType.APPLICATION_JSON).content("""
                        {"nome": "Farinha de trigo", "tipo": "SECO"}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Farinha de trigo"));
    }

    @Test
    void exclusaoRetorna204() throws Exception {
        mockMvc.perform(delete(URL + "/1"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(ingredienteService).excluir(1L);
    }

    // ---------- validação da requisição ----------

    @Test
    void camposInvalidosRetornam400ComAListaDeCampos() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("""
                        {"nome": "   "}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
                .andExpect(jsonPath("$.detail").value("Um ou mais campos são inválidos."))
                .andExpect(jsonPath("$.instance").value(URL))
                .andExpect(jsonPath("$.campos[*].campo", containsInAnyOrder("nome", "tipo")))
                .andExpect(jsonPath("$.campos[?(@.campo == 'nome')].mensagem").value("O nome é obrigatório."))
                .andExpect(jsonPath("$.campos[?(@.campo == 'tipo')].mensagem").value("O tipo é obrigatório."));

        verifyNoInteractions(ingredienteService);
    }

    @Test
    void nomeComMaisDe100CaracteresRetorna400() throws Exception {
        String nomeLongo = "a".repeat(101);

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\": \"" + nomeLongo + "\", \"tipo\": \"SECO\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
                .andExpect(jsonPath("$.campos[0].campo").value("nome"))
                .andExpect(jsonPath("$.campos[0].mensagem").value("O nome deve ter no máximo 100 caracteres."));
    }

    @Test
    void tipoInexistenteRetorna400ComOsValoresAceitos() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("""
                        {"nome": "Gás", "tipo": "GASOSO"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
                .andExpect(jsonPath("$.detail").value(
                        "O valor 'GASOSO' é inválido para o campo 'tipo'. Valores aceitos: SECO, LIQUIDO, REFRIGERADO."));
    }

    @Test
    void jsonMalformadoRetorna400() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{\"nome\": "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
                .andExpect(jsonPath("$.detail").value("O corpo da requisição não é um JSON válido."));
    }

    @Test
    void corpoAusenteRetorna400() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"));
    }

    @Test
    void idNaoNumericoRetorna400() throws Exception {
        mockMvc.perform(get(URL + "/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
                .andExpect(jsonPath("$.detail").value("O valor 'abc' é inválido para o parâmetro 'id'."));
    }

    @Test
    void filtroDeTipoInexistenteRetorna400() throws Exception {
        mockMvc.perform(get(URL).param("tipo", "GASOSO"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DADOS_INVALIDOS"))
                .andExpect(jsonPath("$.detail", containsString("Valores aceitos: SECO, LIQUIDO, REFRIGERADO.")));
    }

    // ---------- erros de negócio ----------

    @Test
    void nomeDuplicadoRetorna409() throws Exception {
        when(ingredienteService.cadastrar(any())).thenThrow(new RegraDeNegocioException(
                HttpStatus.CONFLICT, CodigoErro.INGREDIENTE_DUPLICADO,
                "Já existe um ingrediente com o nome 'Farinha de trigo'."));

        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("""
                        {"nome": "Farinha de trigo", "tipo": "SECO"}
                        """))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.title").value("Conflict"))
                .andExpect(jsonPath("$.codigo").value("INGREDIENTE_DUPLICADO"))
                .andExpect(jsonPath("$.detail").value("Já existe um ingrediente com o nome 'Farinha de trigo'."))
                .andExpect(jsonPath("$.instance").value(URL));
    }

    @Test
    void ingredienteInexistenteRetorna404() throws Exception {
        when(ingredienteService.buscar(99L)).thenThrow(new NaoEncontradoException("Ingrediente 99 não encontrado."));

        mockMvc.perform(get(URL + "/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"))
                .andExpect(jsonPath("$.detail").value("Ingrediente 99 não encontrado."));
    }

    @Test
    void exclusaoDeIngredienteEmUsoRetorna409() throws Exception {
        doThrow(new RegraDeNegocioException(HttpStatus.CONFLICT, CodigoErro.INGREDIENTE_EM_USO,
                "'Leite' não pode ser excluído porque já tem movimentações."))
                .when(ingredienteService).excluir(1L);

        mockMvc.perform(delete(URL + "/1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("INGREDIENTE_EM_USO"));
    }

    // ---------- demais erros ----------

    @Test
    void erroInesperadoRetorna500SemExporDetalhes() throws Exception {
        when(ingredienteService.buscar(1L)).thenThrow(new IllegalStateException("senha do banco: 123"));

        mockMvc.perform(get(URL + "/1"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.codigo").value("ERRO_INTERNO"))
                .andExpect(jsonPath("$.detail").value("Ocorreu um erro inesperado. Tente novamente."));
    }

    @Test
    void metodoNaoPermitidoTambemRecebeCodigo() throws Exception {
        mockMvc.perform(patch(URL + "/1").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().exists("Allow"))
                .andExpect(jsonPath("$.codigo").value("REQUISICAO_INVALIDA"))
                .andExpect(jsonPath("$.detail").value("O método PATCH não é permitido para este recurso."));
    }

    @Test
    void caminhoInexistenteRetorna404() throws Exception {
        mockMvc.perform(get("/api/v1/nada"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"))
                .andExpect(jsonPath("$.detail").value("Recurso não encontrado."))
                .andExpect(jsonPath("$.instance").value("/api/v1/nada"));
    }
}

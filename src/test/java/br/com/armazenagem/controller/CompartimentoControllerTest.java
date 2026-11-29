package br.com.armazenagem.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import br.com.armazenagem.domain.TipoIngrediente;
import br.com.armazenagem.domain.Unidade;
import br.com.armazenagem.dto.CompartimentoResponse;
import br.com.armazenagem.dto.ItemEstoqueResponse;
import br.com.armazenagem.exception.NaoEncontradoException;
import br.com.armazenagem.service.CompartimentoService;

@WebMvcTest(CompartimentoController.class)
class CompartimentoControllerTest {

    private static final String URL = "/api/v1/compartimentos";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CompartimentoService compartimentoService;

    @Test
    void listaOsCompartimentos() throws Exception {
        when(compartimentoService.listar()).thenReturn(List.of(ocupado("C1"), livre("C2")));

        mockMvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].codigo").value("C1"))
                .andExpect(jsonPath("$[1].codigo").value("C2"));
    }

    @Test
    void compartimentoOcupadoTrazTipoCapacidadeEItens() throws Exception {
        when(compartimentoService.buscar("C1")).thenReturn(ocupado("C1"));

        mockMvc.perform(get(URL + "/C1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("C1"))
                .andExpect(jsonPath("$.tipoAtual").value("SECO"))
                .andExpect(jsonPath("$.unidade").value("KG"))
                .andExpect(jsonPath("$.capacidadeMaxima").value(600.0))
                .andExpect(jsonPath("$.quantidadeOcupada").value(250.0))
                .andExpect(jsonPath("$.quantidadeDisponivel").value(350.0))
                .andExpect(jsonPath("$.vazio").value(false))
                .andExpect(jsonPath("$.trocaDeTipoLiberadaEm").value(nullValue()))
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].ingredienteId").value(1))
                .andExpect(jsonPath("$.itens[0].nome").value("Farinha de trigo"))
                .andExpect(jsonPath("$.itens[0].quantidade").value(250.0));
    }

    @Test
    void compartimentoLivreTrazOsCamposDeTipoNulos() throws Exception {
        when(compartimentoService.buscar("C2")).thenReturn(livre("C2"));

        mockMvc.perform(get(URL + "/C2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipoAtual").value(nullValue()))
                .andExpect(jsonPath("$.unidade").value(nullValue()))
                .andExpect(jsonPath("$.capacidadeMaxima").value(nullValue()))
                .andExpect(jsonPath("$.quantidadeDisponivel").value(nullValue()))
                .andExpect(jsonPath("$.quantidadeOcupada").value(0.0))
                .andExpect(jsonPath("$.vazio").value(true))
                .andExpect(jsonPath("$.itens", hasSize(0)));
    }

    @Test
    void dataDeLiberacaoSaiNoFormatoIso() throws Exception {
        CompartimentoResponse esvaziadoHoje = new CompartimentoResponse("C3", TipoIngrediente.LIQUIDO, Unidade.L,
                new BigDecimal("500.000"), new BigDecimal("0.000"), new BigDecimal("500.000"),
                true, LocalDate.of(2026, 11, 30), List.of());
        when(compartimentoService.buscar("C3")).thenReturn(esvaziadoHoje);

        mockMvc.perform(get(URL + "/C3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trocaDeTipoLiberadaEm").value("2026-11-30"));
    }

    @Test
    void codigoInexistenteRetorna404() throws Exception {
        when(compartimentoService.buscar("C9")).thenThrow(new NaoEncontradoException(
                "Compartimento 'C9' não encontrado. Os compartimentos são C1, C2, C3, C4 e C5."));

        mockMvc.perform(get(URL + "/C9"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"))
                .andExpect(jsonPath("$.detail").value(
                        "Compartimento 'C9' não encontrado. Os compartimentos são C1, C2, C3, C4 e C5."));
    }

    private static CompartimentoResponse ocupado(String codigo) {
        return new CompartimentoResponse(codigo, TipoIngrediente.SECO, Unidade.KG,
                new BigDecimal("600.000"), new BigDecimal("250.000"), new BigDecimal("350.000"),
                false, null,
                List.of(new ItemEstoqueResponse(1L, "Farinha de trigo", new BigDecimal("250.000"))));
    }

    private static CompartimentoResponse livre(String codigo) {
        return new CompartimentoResponse(codigo, null, null, null, new BigDecimal("0.000"), null,
                true, null, List.of());
    }
}

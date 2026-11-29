package br.com.armazenagem;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

import br.com.armazenagem.domain.Compartimento;
import br.com.armazenagem.repository.CompartimentoRepository;

/**
 * Sobe a aplicação inteira sobre o H2 em modo MySQL. Além dos cenários abaixo,
 * a própria inicialização confere que as migrações rodam e que o mapeamento
 * das entidades bate com o esquema ({@code ddl-auto=validate}).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ArmazenagemIntegrationTest {

    private static final String INGREDIENTES = "/api/v1/ingredientes";
    private static final String COMPARTIMENTOS = "/api/v1/compartimentos";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CompartimentoRepository compartimentoRepository;

    @Test
    void asMigracoesCriamExatamenteOsCincoCompartimentosSemTipo() {
        assertThat(compartimentoRepository.findAllByOrderByCodigoAsc())
                .extracting(Compartimento::getCodigo)
                .containsExactly("C1", "C2", "C3", "C4", "C5");

        assertThat(compartimentoRepository.findAll())
                .allSatisfy(compartimento -> {
                    assertThat(compartimento.getTipoAtual()).isNull();
                    assertThat(compartimento.getUltimaMovimentacaoEm()).isNull();
                });
    }

    @Test
    void aApiListaOsCincoCompartimentosVazios() throws Exception {
        mockMvc.perform(get(COMPARTIMENTOS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[0].codigo").value("C1"))
                .andExpect(jsonPath("$[4].codigo").value("C5"))
                .andExpect(jsonPath("$[0].vazio").value(true))
                .andExpect(jsonPath("$[0].quantidadeOcupada").value(0.0))
                .andExpect(jsonPath("$[0].itens", hasSize(0)));

        mockMvc.perform(get(COMPARTIMENTOS + "/c3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("C3"));

        mockMvc.perform(get(COMPARTIMENTOS + "/C6"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));
    }

    @Test
    void cicloCompletoDeUmIngrediente() throws Exception {
        // cadastra
        String criado = mockMvc.perform(post(INGREDIENTES).contentType(MediaType.APPLICATION_JSON).content("""
                        {"nome": "Leite integral", "tipo": "LIQUIDO"}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.unidade").value("L"))
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(criado, "$.id");

        // o mesmo nome, com outra caixa, é recusado
        mockMvc.perform(post(INGREDIENTES).contentType(MediaType.APPLICATION_JSON).content("""
                        {"nome": "LEITE INTEGRAL", "tipo": "REFRIGERADO"}
                        """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("INGREDIENTE_DUPLICADO"));

        // busca
        mockMvc.perform(get(INGREDIENTES + "/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Leite integral"));

        // altera nome e tipo (ainda não há movimentações)
        mockMvc.perform(put(INGREDIENTES + "/" + id).contentType(MediaType.APPLICATION_JSON).content("""
                        {"nome": "Leite desnatado", "tipo": "REFRIGERADO"}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Leite desnatado"))
                .andExpect(jsonPath("$.tipo").value("REFRIGERADO"))
                .andExpect(jsonPath("$.unidade").value("KG"));

        // manter o próprio nome na alteração não conta como duplicidade
        mockMvc.perform(put(INGREDIENTES + "/" + id).contentType(MediaType.APPLICATION_JSON).content("""
                        {"nome": "Leite desnatado", "tipo": "LIQUIDO"}
                        """))
                .andExpect(status().isOk());

        // exclui
        mockMvc.perform(delete(INGREDIENTES + "/" + id)).andExpect(status().isNoContent());
        mockMvc.perform(get(INGREDIENTES + "/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));
    }

    @Test
    void filtrosDaListagem() throws Exception {
        cadastrar("Farinha de trigo", "SECO");
        cadastrar("Farinha de milho", "SECO");
        cadastrar("Óleo de soja", "LIQUIDO");
        cadastrar("Manteiga 100%", "REFRIGERADO");

        // por trecho do nome, sem diferenciar maiúsculas, em ordem alfabética
        mockMvc.perform(get(INGREDIENTES).param("nome", "FARINHA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].nome").value("Farinha de milho"))
                .andExpect(jsonPath("$[1].nome").value("Farinha de trigo"));

        // por tipo
        mockMvc.perform(get(INGREDIENTES).param("tipo", "LIQUIDO"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].nome").value("Óleo de soja"));

        // combinados
        mockMvc.perform(get(INGREDIENTES).param("nome", "milho").param("tipo", "SECO"))
                .andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(get(INGREDIENTES).param("nome", "milho").param("tipo", "LIQUIDO"))
                .andExpect(jsonPath("$", hasSize(0)));

        // "%" digitado pelo usuário é texto, não curinga
        mockMvc.perform(get(INGREDIENTES).param("nome", "100%"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].nome").value("Manteiga 100%"));
        mockMvc.perform(get(INGREDIENTES).param("nome", "%soja"))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    private void cadastrar(String nome, String tipo) throws Exception {
        mockMvc.perform(post(INGREDIENTES).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\": \"%s\", \"tipo\": \"%s\"}".formatted(nome, tipo)))
                .andExpect(status().isCreated());
    }
}

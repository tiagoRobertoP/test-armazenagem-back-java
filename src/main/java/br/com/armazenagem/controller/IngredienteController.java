package br.com.armazenagem.controller;

import java.net.URI;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import br.com.armazenagem.domain.TipoIngrediente;
import br.com.armazenagem.dto.IngredienteRequest;
import br.com.armazenagem.dto.IngredienteResponse;
import br.com.armazenagem.service.IngredienteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@Tag(name = "Ingredientes", description = "Cadastro dos ingredientes que podem ser armazenados")
@RestController
@RequestMapping("/api/v1/ingredientes")
public class IngredienteController {

    private final IngredienteService ingredienteService;

    public IngredienteController(IngredienteService ingredienteService) {
        this.ingredienteService = ingredienteService;
    }

    @Operation(summary = "Cadastra um ingrediente",
            description = "O nome é único, sem diferenciar maiúsculas nem acentos.")
    @RespostasDeErro.Requisicao
    @RespostasDeErro.Conflito
    @PostMapping
    public ResponseEntity<IngredienteResponse> cadastrar(@Valid @RequestBody IngredienteRequest request) {
        IngredienteResponse criado = ingredienteService.cadastrar(request);
        URI local = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(criado.id())
                .toUri();
        return ResponseEntity.created(local).body(criado);
    }

    @Operation(summary = "Lista os ingredientes", description = "Em ordem alfabética. Os filtros são opcionais.")
    @RespostasDeErro.Requisicao
    @GetMapping
    public List<IngredienteResponse> listar(
            @Parameter(description = "Trecho do nome, sem diferenciar maiúsculas")
            @RequestParam(required = false) String nome,
            @RequestParam(required = false) TipoIngrediente tipo) {
        return ingredienteService.listar(nome, tipo);
    }

    @Operation(summary = "Detalha um ingrediente")
    @RespostasDeErro.NaoEncontrado
    @GetMapping("/{id}")
    public IngredienteResponse buscar(@PathVariable Long id) {
        return ingredienteService.buscar(id);
    }

    @Operation(summary = "Altera um ingrediente",
            description = "O tipo só pode mudar enquanto o ingrediente não tiver movimentações.")
    @RespostasDeErro.Requisicao
    @RespostasDeErro.NaoEncontrado
    @RespostasDeErro.Conflito
    @PutMapping("/{id}")
    public IngredienteResponse alterar(@PathVariable Long id, @Valid @RequestBody IngredienteRequest request) {
        return ingredienteService.alterar(id, request);
    }

    @Operation(summary = "Exclui um ingrediente",
            description = "Só é possível enquanto o ingrediente não tiver movimentações.")
    @RespostasDeErro.NaoEncontrado
    @RespostasDeErro.Conflito
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable Long id) {
        ingredienteService.excluir(id);
    }
}

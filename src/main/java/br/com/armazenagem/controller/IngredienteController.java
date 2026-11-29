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
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/ingredientes")
public class IngredienteController {

    private final IngredienteService ingredienteService;

    public IngredienteController(IngredienteService ingredienteService) {
        this.ingredienteService = ingredienteService;
    }

    @PostMapping
    public ResponseEntity<IngredienteResponse> cadastrar(@Valid @RequestBody IngredienteRequest request) {
        IngredienteResponse criado = ingredienteService.cadastrar(request);
        URI local = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(criado.id())
                .toUri();
        return ResponseEntity.created(local).body(criado);
    }

    @GetMapping
    public List<IngredienteResponse> listar(
            @RequestParam(required = false) String nome,
            @RequestParam(required = false) TipoIngrediente tipo) {
        return ingredienteService.listar(nome, tipo);
    }

    @GetMapping("/{id}")
    public IngredienteResponse buscar(@PathVariable Long id) {
        return ingredienteService.buscar(id);
    }

    @PutMapping("/{id}")
    public IngredienteResponse alterar(@PathVariable Long id, @Valid @RequestBody IngredienteRequest request) {
        return ingredienteService.alterar(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable Long id) {
        ingredienteService.excluir(id);
    }
}

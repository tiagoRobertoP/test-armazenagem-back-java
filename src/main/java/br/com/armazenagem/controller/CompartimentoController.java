package br.com.armazenagem.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.armazenagem.dto.CompartimentoResponse;
import br.com.armazenagem.service.CompartimentoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Compartimentos", description = "Situação dos compartimentos C1 a C5")
@RestController
@RequestMapping("/api/v1/compartimentos")
public class CompartimentoController {

    private final CompartimentoService compartimentoService;

    public CompartimentoController(CompartimentoService compartimentoService) {
        this.compartimentoService = compartimentoService;
    }

    @Operation(summary = "Lista os 5 compartimentos",
            description = "Traz, para cada um, o tipo armazenado, a ocupação, o espaço livre e o saldo por ingrediente.")
    @GetMapping
    public List<CompartimentoResponse> listar() {
        return compartimentoService.listar();
    }

    @Operation(summary = "Detalha um compartimento")
    @RespostasDeErro.NaoEncontrado
    @GetMapping("/{codigo}")
    public CompartimentoResponse buscar(
            @Parameter(description = "Código do compartimento, de C1 a C5", example = "C1")
            @PathVariable String codigo) {
        return compartimentoService.buscar(codigo);
    }
}

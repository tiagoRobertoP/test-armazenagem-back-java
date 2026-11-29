package br.com.armazenagem.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.armazenagem.dto.CompartimentoResponse;
import br.com.armazenagem.service.CompartimentoService;

@RestController
@RequestMapping("/api/v1/compartimentos")
public class CompartimentoController {

    private final CompartimentoService compartimentoService;

    public CompartimentoController(CompartimentoService compartimentoService) {
        this.compartimentoService = compartimentoService;
    }

    @GetMapping
    public List<CompartimentoResponse> listar() {
        return compartimentoService.listar();
    }

    @GetMapping("/{codigo}")
    public CompartimentoResponse buscar(@PathVariable String codigo) {
        return compartimentoService.buscar(codigo);
    }
}

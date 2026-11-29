package br.com.armazenagem.dto;

import java.time.Instant;

import br.com.armazenagem.domain.Ingrediente;
import br.com.armazenagem.domain.TipoIngrediente;
import br.com.armazenagem.domain.Unidade;

public record IngredienteResponse(
        Long id,
        String nome,
        TipoIngrediente tipo,
        Unidade unidade,
        Instant criadoEm,
        Instant atualizadoEm) {

    public static IngredienteResponse de(Ingrediente ingrediente) {
        return new IngredienteResponse(
                ingrediente.getId(),
                ingrediente.getNome(),
                ingrediente.getTipo(),
                ingrediente.getTipo().getUnidade(),
                ingrediente.getCriadoEm(),
                ingrediente.getAtualizadoEm());
    }
}

package br.com.armazenagem.dto;

import java.math.BigDecimal;

import br.com.armazenagem.domain.Estoque;

/** Saldo de um ingrediente dentro de um compartimento. */
public record ItemEstoqueResponse(Long ingredienteId, String nome, BigDecimal quantidade) {

    public static ItemEstoqueResponse de(Estoque estoque) {
        return new ItemEstoqueResponse(
                estoque.getIngrediente().getId(),
                estoque.getIngrediente().getNome(),
                estoque.getQuantidade());
    }
}

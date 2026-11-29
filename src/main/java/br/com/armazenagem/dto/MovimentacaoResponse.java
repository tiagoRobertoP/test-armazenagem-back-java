package br.com.armazenagem.dto;

import java.math.BigDecimal;
import java.time.Instant;

import br.com.armazenagem.domain.Movimentacao;
import br.com.armazenagem.domain.TipoIngrediente;
import br.com.armazenagem.domain.TipoOperacao;
import br.com.armazenagem.domain.Unidade;

/**
 * Registro de histórico de uma entrada ou saída.
 *
 * @param tipoIngrediente tipo do ingrediente no momento da movimentação
 * @param compartimento   código do compartimento
 */
public record MovimentacaoResponse(
        Long id,
        Instant dataHora,
        TipoOperacao tipoOperacao,
        BigDecimal quantidade,
        Unidade unidade,
        TipoIngrediente tipoIngrediente,
        String responsavel,
        String compartimento,
        IngredienteResumo ingrediente) {

    public record IngredienteResumo(Long id, String nome) {
    }

    public static MovimentacaoResponse de(Movimentacao movimentacao) {
        return new MovimentacaoResponse(
                movimentacao.getId(),
                movimentacao.getDataHora(),
                movimentacao.getTipoOperacao(),
                movimentacao.getQuantidade(),
                movimentacao.getUnidade(),
                movimentacao.getTipoIngrediente(),
                movimentacao.getResponsavel(),
                movimentacao.getCompartimento().getCodigo(),
                new IngredienteResumo(
                        movimentacao.getIngrediente().getId(),
                        movimentacao.getIngrediente().getNome()));
    }
}

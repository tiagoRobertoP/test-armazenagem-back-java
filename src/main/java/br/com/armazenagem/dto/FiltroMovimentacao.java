package br.com.armazenagem.dto;

import java.time.LocalDate;

import br.com.armazenagem.domain.TipoIngrediente;
import br.com.armazenagem.domain.TipoOperacao;

/**
 * Filtros da consulta do histórico. Todos são opcionais e se combinam.
 *
 * @param compartimento código do compartimento, de C1 a C5
 * @param responsavel   trecho do nome do responsável
 * @param de            primeiro dia do período, inclusive, no horário do armazém
 * @param ate           último dia do período, inclusive, no horário do armazém
 */
public record FiltroMovimentacao(
        String compartimento,
        Long ingredienteId,
        TipoIngrediente tipoIngrediente,
        TipoOperacao tipoOperacao,
        String responsavel,
        LocalDate de,
        LocalDate ate) {

    public static FiltroMovimentacao semFiltros() {
        return new FiltroMovimentacao(null, null, null, null, null, null, null);
    }
}

package br.com.armazenagem.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import br.com.armazenagem.domain.TipoIngrediente;
import br.com.armazenagem.domain.Unidade;

/**
 * Situação de um compartimento.
 *
 * <p>Em um compartimento livre (nunca usado, ou vazio e já liberado para outro
 * tipo), {@code tipoAtual}, {@code unidade}, {@code capacidadeMaxima} e
 * {@code quantidadeDisponivel} são nulos: a capacidade só é conhecida quando há
 * um tipo.
 *
 * @param trocaDeTipoLiberadaEm preenchido quando o compartimento está vazio mas
 *                              ainda preso ao tipo que armazenou hoje; é o dia a
 *                              partir do qual ele aceita outro tipo
 */
public record CompartimentoResponse(
        String codigo,
        TipoIngrediente tipoAtual,
        Unidade unidade,
        BigDecimal capacidadeMaxima,
        BigDecimal quantidadeOcupada,
        BigDecimal quantidadeDisponivel,
        boolean vazio,
        LocalDate trocaDeTipoLiberadaEm,
        List<ItemEstoqueResponse> itens) {
}

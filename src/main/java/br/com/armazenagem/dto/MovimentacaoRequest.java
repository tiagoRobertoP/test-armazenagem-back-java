package br.com.armazenagem.dto;

import java.math.BigDecimal;

import br.com.armazenagem.domain.TipoOperacao;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Pedido de entrada ou saída.
 *
 * @param compartimento código do compartimento, de C1 a C5
 */
public record MovimentacaoRequest(

        @NotNull(message = "O tipo de operação é obrigatório.")
        TipoOperacao tipoOperacao,

        @NotBlank(message = "O compartimento é obrigatório.")
        String compartimento,

        @NotNull(message = "O ingrediente é obrigatório.")
        Long ingredienteId,

        @NotNull(message = "A quantidade é obrigatória.")
        @Positive(message = "A quantidade deve ser maior que zero.")
        @Digits(integer = 7, fraction = 3,
                message = "A quantidade deve ter no máximo 7 dígitos inteiros e 3 casas decimais.")
        BigDecimal quantidade,

        @NotBlank(message = "O responsável é obrigatório.")
        @Size(max = 100, message = "O responsável deve ter no máximo 100 caracteres.")
        String responsavel) {
}

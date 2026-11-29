package br.com.armazenagem.dto;

import br.com.armazenagem.domain.TipoIngrediente;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record IngredienteRequest(

        @Schema(example = "Farinha de trigo")
        @NotBlank(message = "O nome é obrigatório.")
        @Size(max = 100, message = "O nome deve ter no máximo 100 caracteres.")
        String nome,

        @Schema(example = "SECO")
        @NotNull(message = "O tipo é obrigatório.")
        TipoIngrediente tipo) {
}

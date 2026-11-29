package br.com.resgatepratico.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record MovimentacaoEstoqueRequest(
        @NotNull @Positive Long itemId,
        @NotNull @Positive Integer quantidade
) {
}

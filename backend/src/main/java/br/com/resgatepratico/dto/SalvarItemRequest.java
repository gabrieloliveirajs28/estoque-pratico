package br.com.resgatepratico.dto;

import jakarta.validation.constraints.NotBlank;

public record SalvarItemRequest(
        @NotBlank String nome,
        @NotBlank String categoria,
        Boolean retornavel
) {
}

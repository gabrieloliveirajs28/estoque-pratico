package br.com.resgatepratico.dto;

import jakarta.validation.constraints.NotNull;

public record SituacaoUsuarioRequest(@NotNull Boolean ativo) {
}

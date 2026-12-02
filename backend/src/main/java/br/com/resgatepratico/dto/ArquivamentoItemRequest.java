package br.com.resgatepratico.dto;

import jakarta.validation.constraints.NotNull;

public record ArquivamentoItemRequest(@NotNull Boolean arquivado) {
}

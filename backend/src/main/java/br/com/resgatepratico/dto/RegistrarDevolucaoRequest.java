package br.com.resgatepratico.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record RegistrarDevolucaoRequest(@NotNull @Positive Integer quantidade) { }

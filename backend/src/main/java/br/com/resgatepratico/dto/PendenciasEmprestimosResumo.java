package br.com.resgatepratico.dto;

// As duas medidas são calculadas juntas, sobre os mesmos empréstimos abertos.
public record PendenciasEmprestimosResumo(long emprestimosAbertos, long unidadesPendentes) {
}

package br.com.resgatepratico.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record DashboardResumo(LocalDate dataReferencia, String fusoHorario, Instant atualizadoEm,
        long totalItens, long itensSemEstoque, Long entradasHoje, long saidasHoje,
        List<MovimentacaoResumo> movimentacoesRecentes, long emprestimosAbertos, long unidadesPendentes) {
}

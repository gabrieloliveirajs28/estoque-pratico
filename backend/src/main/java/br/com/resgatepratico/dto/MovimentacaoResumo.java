package br.com.resgatepratico.dto;

import java.time.Instant;

import br.com.resgatepratico.model.Movimentacao;
import br.com.resgatepratico.model.TipoMovimentacao;

public record MovimentacaoResumo(Long id, Long itemId, String itemNome,
        TipoMovimentacao tipo, int quantidade, Instant data, String responsavelNome,
        Long responsavelId, Long emprestimoId, Long saidaOrigemId) {

    public static MovimentacaoResumo de(Movimentacao movimentacao) {
        return new MovimentacaoResumo(
                movimentacao.getId(), movimentacao.getItem().getId(), movimentacao.getItem().getNome(),
                movimentacao.getTipo(), movimentacao.getQuantidade(), movimentacao.getData(),
                movimentacao.getResponsavel().getNome(), movimentacao.getResponsavel().getId(),
                movimentacao.getEmprestimo() == null ? null : movimentacao.getEmprestimo().getId(),
                movimentacao.getEmprestimo() == null ? null : movimentacao.getEmprestimo().getSaida().getId()
        );
    }
}

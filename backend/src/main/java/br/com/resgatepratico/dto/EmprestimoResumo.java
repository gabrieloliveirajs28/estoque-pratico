package br.com.resgatepratico.dto;

import java.time.Instant;

import br.com.resgatepratico.model.Emprestimo;
import br.com.resgatepratico.model.Movimentacao;

public record EmprestimoResumo(Long id, Long itemId, String itemNome, String responsavelNome, Instant dataRetirada,
        int quantidadeRetirada, int quantidadeDevolvida, int quantidadePendente, boolean aberto, Long responsavelId) {

    public static EmprestimoResumo de(Emprestimo emprestimo) {
        Movimentacao saida = emprestimo.getSaida();
        return new EmprestimoResumo(emprestimo.getId(), saida.getItem().getId(), saida.getItem().getNome(),
                saida.getResponsavel().getNome(), saida.getData(), saida.getQuantidade(),
                emprestimo.getQuantidadeDevolvida(), emprestimo.getQuantidadePendente(), emprestimo.isAberto(),
                saida.getResponsavel().getId());
    }
}

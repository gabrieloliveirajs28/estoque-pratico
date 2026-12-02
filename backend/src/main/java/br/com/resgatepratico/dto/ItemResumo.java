package br.com.resgatepratico.dto;

import br.com.resgatepratico.model.Item;

public record ItemResumo(Long id, String nome, String categoria, int quantidadeDisponivel, boolean retornavel,
        boolean arquivado) {

    public static ItemResumo de(Item item) {
        return new ItemResumo(
                item.getId(),
                item.getNome(),
                item.getCategoria(),
                item.getQuantidadeDisponivel(),
                item.isRetornavel(),
                item.isArquivado()
        );
    }
}

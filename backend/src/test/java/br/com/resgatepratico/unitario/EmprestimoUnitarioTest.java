package br.com.resgatepratico.unitario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import br.com.resgatepratico.model.Emprestimo;
import br.com.resgatepratico.model.Item;
import br.com.resgatepratico.model.Movimentacao;
import br.com.resgatepratico.model.Perfil;
import br.com.resgatepratico.model.TipoMovimentacao;
import br.com.resgatepratico.model.Usuario;

class EmprestimoUnitarioTest {

    @Test
    @DisplayName("UNI-02 - Calcula a pendência sem modificar os dados de origem")
    void calculaPendenciaDepoisDeDevolucoesParciais() {
        Movimentacao saida = retiradaDeDez();
        Emprestimo emprestimo = new Emprestimo(saida);
        List<Integer> devolucoes = List.of(3, 4);
        devolucoes.forEach(emprestimo::registrarDevolucao);

        assertEquals(3, emprestimo.getQuantidadePendente());
        assertEquals(7, emprestimo.getQuantidadeDevolvida());
        assertEquals(10, saida.getQuantidade());
        assertEquals(List.of(3, 4), devolucoes);
    }

    @Test
    void impedeDevolucoesAcimaDaPendenciaOuAposEncerramento() {
        Emprestimo emprestimo = new Emprestimo(retiradaDeDez());
        emprestimo.registrarDevolucao(8);
        assertThrows(IllegalArgumentException.class, () -> emprestimo.registrarDevolucao(3));
        assertThrows(IllegalArgumentException.class, () -> emprestimo.registrarDevolucao(0));
        assertEquals(2, emprestimo.getQuantidadePendente());
        emprestimo.registrarDevolucao(2);
        assertFalse(emprestimo.isAberto());
        assertThrows(IllegalArgumentException.class, () -> emprestimo.registrarDevolucao(1));
        assertEquals(10, emprestimo.getQuantidadeDevolvida());
    }

    private Movimentacao retiradaDeDez() {
        return new Movimentacao(new Item("Corda", "Equipamentos"),
                new Usuario("Funcionário", "funcionario@teste.com", "hash-teste", Perfil.FUNCIONARIO),
                10, TipoMovimentacao.SAIDA);
    }
}

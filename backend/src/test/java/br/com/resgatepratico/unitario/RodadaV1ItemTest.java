package br.com.resgatepratico.unitario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import br.com.resgatepratico.model.Item;

class RodadaV1ItemTest {

    @Test
    void uni01EntradaQuatroComSaldoSeisTerminaEmDez() {
        Item item = new Item("Corda", "Treino");
        item.registrarEntrada(6);
        item.registrarEntrada(4);
        assertEquals(10, item.getQuantidadeDisponivel());
    }

    @Test
    void uni02SaidaCincoComSaldoTresERecusadaSemAlterarSaldo() {
        Item item = new Item("Corda", "Treino");
        item.registrarEntrada(3);
        assertThrows(IllegalArgumentException.class, () -> item.registrarSaida(5));
        assertEquals(3, item.getQuantidadeDisponivel());
    }

    @Test
    void uni03EntradaESaidaRecusamZeroEMenosUm() {
        Item item = new Item("Corda", "Treino");
        item.registrarEntrada(3);
        for (int quantidade : new int[] {0, -1}) {
            assertThrows(IllegalArgumentException.class, () -> item.registrarEntrada(quantidade));
            assertThrows(IllegalArgumentException.class, () -> item.registrarSaida(quantidade));
        }
        assertEquals(3, item.getQuantidadeDisponivel());
    }
}

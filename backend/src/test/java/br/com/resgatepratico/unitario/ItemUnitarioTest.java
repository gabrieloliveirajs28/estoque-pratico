package br.com.resgatepratico.unitario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import br.com.resgatepratico.model.Item;

class ItemUnitarioTest {

    @Test
    @DisplayName("UNI-01 - Impedir saída superior ao saldo")
    void uni01ImpedeSaidaSuperiorAoSaldoSemAlterarQuantidade() {
        Item item = new Item("Corda de teste", "Equipamentos");
        item.registrarEntrada(5);

        IllegalArgumentException falha = assertThrows(IllegalArgumentException.class,
                () -> item.registrarSaida(6));

        assertEquals("Quantidade insuficiente em estoque.", falha.getMessage());
        assertEquals(5, item.getQuantidadeDisponivel());
    }
}

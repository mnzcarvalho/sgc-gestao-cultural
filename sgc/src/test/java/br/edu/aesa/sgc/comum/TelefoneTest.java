package br.edu.aesa.sgc.comum;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TelefoneTest {

    @Test
    void celularEFixoComDdd() {
        assertEquals("(81) 99999-1234", Telefone.formatar("81999991234"));
        assertEquals("(81) 99999-1234", Telefone.formatar("(81) 9 9999-1234"));
        assertEquals("(81) 3333-4444", Telefone.formatar("8133334444"));
        assertEquals("(81) 99999-1234", Telefone.formatar("+55 81 99999-1234"));
        assertEquals("(81) 99999-1234", Telefone.formatar("081 99999 1234"));
    }

    @Test
    void semDddSoGanhaOHifen() {
        assertEquals("99999-1234", Telefone.formatar("999991234"));
        assertEquals("3333-4444", Telefone.formatar("33334444"));
    }

    @Test
    void estrangeiroTextoOuTamanhoEstranhoFicamComoEstao() {
        assertEquals("+1 415 555 0100", Telefone.formatar("+1 415 555 0100"));
        assertEquals("81 3333-4444 ramal 2", Telefone.formatar("81 3333-4444 ramal 2"));
        assertEquals("123", Telefone.formatar("123"));
        assertNull(Telefone.formatar("  "));
        assertNull(Telefone.formatar(null));
    }
}

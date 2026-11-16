package br.edu.aesa.sgc.comum;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static br.edu.aesa.sgc.comum.SituacaoPrazo.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class SituacaoPrazoTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 11, 16);

    @Test
    void semDataNaoTemPrazo() {
        assertEquals(SEM_PRAZO, SituacaoPrazo.de(null, HOJE));
    }

    @Test
    void dataPassadaEstaVencida() {
        assertEquals(VENCIDO, SituacaoPrazo.de(HOJE.minusDays(1), HOJE));
    }

    @Test
    void vencerHojeAindaEhProximo() {
        assertEquals(PROXIMO, SituacaoPrazo.de(HOJE, HOJE));
    }

    @Test
    void ate30DiasEhProximoEDepoisDisso0EmDia() {
        assertEquals(PROXIMO, SituacaoPrazo.de(HOJE.plusDays(30), HOJE));
        assertEquals(EM_DIA, SituacaoPrazo.de(HOJE.plusDays(31), HOJE));
    }
}

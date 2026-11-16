package br.edu.aesa.sgc.comum;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static br.edu.aesa.sgc.comum.SituacaoPrazo.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Bordas de SituacaoPrazo (30/31 dias) e as utilidades de Texto. */
class BordasEUtilidadesTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 2, 28);   // perto de fim de mês, para pegar erro de calendário

    @Test
    void trintaDiasAindaEhProximoETrintaEUmEhEmDia() {
        assertEquals(PROXIMO, SituacaoPrazo.de(HOJE.plusDays(29), HOJE));
        assertEquals(PROXIMO, SituacaoPrazo.de(HOJE.plusDays(30), HOJE));
        assertEquals(EM_DIA, SituacaoPrazo.de(HOJE.plusDays(31), HOJE));
        assertEquals(EM_DIA, SituacaoPrazo.de(HOJE.plusDays(365), HOJE));
    }

    @Test
    void ontemEstaVencidoEHojeNao() {
        assertEquals(VENCIDO, SituacaoPrazo.de(HOJE.minusDays(1), HOJE));
        assertEquals(PROXIMO, SituacaoPrazo.de(HOJE, HOJE));
    }

    @Test
    void bordasContamDiasDeCalendarioAtravessandoOAnoBissexto() {
        LocalDate hoje = LocalDate.of(2027, 12, 31);
        assertEquals(PROXIMO, SituacaoPrazo.de(LocalDate.of(2028, 1, 30), hoje));
        assertEquals(EM_DIA, SituacaoPrazo.de(LocalDate.of(2028, 1, 31), hoje));
    }

    @Test
    void rotuloECssDeCadaSituacao() {
        assertEquals("Vencido", VENCIDO.getRotulo());
        assertEquals("perigo", VENCIDO.getCss());
        assertEquals("aviso", PROXIMO.getCss());
        assertEquals("ok", EM_DIA.getCss());
        assertEquals("ok", SEM_PRAZO.getCss());
    }

    @Test
    void normalizarTiraAcentosEspacosRepetidosEMaiusculas() {
        assertEquals("curriculo vitae", Texto.normalizar("  Currículo   VITAE "));
        assertEquals("acao e coracao", Texto.normalizar("Ação\te\nCoração"));
    }

    @Test
    void normalizarTrataNuloEVazio() {
        assertEquals("", Texto.normalizar(null));
        assertEquals("", Texto.normalizar(""));
        assertEquals("", Texto.normalizar("   \t "));
    }

    @Test
    void normalizarFazAcentuacaoDecompostaEComposta() {
        assertEquals("e", Texto.normalizar("é"));   // 'e' + acento combinante
        assertEquals("e", Texto.normalizar("é"));    // 'é' composto
    }

    @Test
    void limparMantemAcentosEMaiusculasMasJuntaEspacos() {
        assertEquals("Currículo Vitae", Texto.limpar("  Currículo \t  Vitae  "));
        assertEquals("", Texto.limpar(null));
        assertEquals("", Texto.limpar("   "));
    }
}

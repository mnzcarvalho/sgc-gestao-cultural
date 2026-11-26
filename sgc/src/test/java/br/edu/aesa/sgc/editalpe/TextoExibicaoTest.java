package br.edu.aesa.sgc.editalpe;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TextoExibicaoTest {

    @Test
    void tituloTodoEmMaiusculasFicaComIniciaisEMantemSiglasENumeros() {
        assertEquals("Chamamento Público Nº 006/2026 Edital PNAB de Premiação de Pontos e Pontões de Cultura de Arcoverde",
                TextoExibicao.suavizar("CHAMAMENTO PÚBLICO Nº 006/2026 EDITAL PNAB DE PREMIAÇÃO DE PONTOS E PONTÕES DE CULTURA DE ARCOVERDE"));
        assertEquals("Prefeitura Municipal de Arcoverde", TextoExibicao.suavizar("PREFEITURA MUNICIPAL DE ARCOVERDE"));
        assertEquals("Edital Nº 02/2026 - Subsídio - PNAB Santa Maria da Boa Vista",
                TextoExibicao.suavizar("EDITAL Nº 02/2026 - SUBSÍDIO - PNAB SANTA MARIA DA BOA VISTA"));
    }

    @Test
    void textoComMinusculasOuCurtoNaoMuda() {
        assertEquals("Voz Contra a Violência Doméstica", TextoExibicao.suavizar("Voz Contra a Violência Doméstica"));
        assertEquals("PNAB", TextoExibicao.suavizar("PNAB"));
        assertNull(TextoExibicao.suavizar(null));
    }

    @Test
    void conectivoNoComecoFicaMaiusculo() {
        assertEquals("A Cultura do Agreste", TextoExibicao.suavizar("A CULTURA DO AGRESTE"));
    }
}

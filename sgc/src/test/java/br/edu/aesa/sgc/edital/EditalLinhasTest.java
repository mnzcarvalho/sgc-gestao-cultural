package br.edu.aesa.sgc.edital;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Como o texto "um documento por linha" vira a lista de documentos exigidos. */
class EditalLinhasTest {

    @Test
    void nuloViraListaVazia() {
        assertEquals(List.of(), EditalService.linhas(null));
    }

    @Test
    void textoVazioOuSoComEspacosEQuebrasDeLinhaViraListaVazia() {
        assertEquals(List.of(), EditalService.linhas(""));
        assertEquals(List.of(), EditalService.linhas("   "));
        assertEquals(List.of(), EditalService.linhas("\n\n\r\n\r\n"));
        assertEquals(List.of(), EditalService.linhas(" \n \t \n  "));
    }

    @Test
    void linhasIguaisSaoUnidasMantendoAOrdemDaPrimeira() {
        assertEquals(List.of("RG", "CPF", "Currículo"), EditalService.linhas("RG\nCPF\nRG\nCurrículo\nCPF"));
    }

    @Test
    void espacosNasPontasSaoRemovidosAntesDeComparar() {
        assertEquals(List.of("RG"), EditalService.linhas("RG\n  RG  \n\tRG"));
        assertEquals(List.of("Certidão de nascimento"), EditalService.linhas("   Certidão de nascimento   "));
    }

    @Test
    void espacosNoMeioSaoPreservados() {
        assertEquals(List.of("Comprovante  de   residência"), EditalService.linhas("Comprovante  de   residência"));
    }

    @Test
    void aceitaQuebrasDeLinhaDeWindowsEDeUnix() {
        assertEquals(List.of("A", "B", "C"), EditalService.linhas("A\r\nB\nC"));
    }

    @Test
    void duplicadosSoSaoUnidosQuandoExatosMaiusculasContam() {
        assertEquals(List.of("RG", "rg"), EditalService.linhas("RG\nrg"));
    }
}

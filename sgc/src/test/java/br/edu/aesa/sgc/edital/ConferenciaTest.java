package br.edu.aesa.sgc.edital;

import br.edu.aesa.sgc.documento.Documento;
import br.edu.aesa.sgc.edital.Conferencia.Situacao;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ConferenciaTest {

    private static final LocalDate PRAZO = LocalDate.of(2027, 3, 1);

    private Documento doc(String tipo, LocalDate validade) {
        var categoria = new br.edu.aesa.sgc.catalogo.Opcao(tipo, br.edu.aesa.sgc.catalogo.TipoOpcao.CATEGORIA_DOC, null);
        return new Documento(null, null, categoria, tipo + ".pdf", "x-" + tipo, "application/pdf", 1, validade, LocalDateTime.now());
    }

    @Test
    void editalSemDocumentosExigidosNaoEstaPronto() {
        var r = Conferencia.conferir(List.of(), PRAZO, List.of(doc("RG", null)));
        assertTrue(r.itens().isEmpty());
        assertFalse(r.pronto());
    }

    @Test
    void documentoEnviadoESemValidadeEstaOk() {
        var r = Conferencia.conferir(List.of("RG"), PRAZO, List.of(doc("RG", null)));
        assertEquals(Situacao.OK, r.itens().get(0).situacao());
        assertTrue(r.pronto());
    }

    @Test
    void documentoQueNaoFoiEnviadoEstaFaltando() {
        var r = Conferencia.conferir(List.of("RG", "Currículo"), PRAZO, List.of(doc("RG", null)));
        assertEquals(Situacao.FALTANDO, r.itens().get(1).situacao());
        assertFalse(r.pronto());
        assertEquals(1, r.quantos(Situacao.FALTANDO));
    }

    @Test
    void documentoQueVenceAntesDoPrazoDoEditalNaoServe() {
        var r = Conferencia.conferir(List.of("RG"), PRAZO, List.of(doc("RG", PRAZO.minusDays(1))));
        assertEquals(Situacao.VENCE_ANTES_DO_PRAZO, r.itens().get(0).situacao());
    }

    @Test
    void documentoQueVenceNoDiaDoPrazoServe() {
        var r = Conferencia.conferir(List.of("RG"), PRAZO, List.of(doc("RG", PRAZO)));
        assertEquals(Situacao.OK, r.itens().get(0).situacao());
    }

    @Test
    void bastaUmDocumentoValidoMesmoQueOutroTenhaVencido() {
        var r = Conferencia.conferir(List.of("RG"), PRAZO,
                List.of(doc("RG", PRAZO.minusDays(10)), doc("RG", PRAZO.plusYears(1))));
        assertEquals(Situacao.OK, r.itens().get(0).situacao());
    }

    @Test
    void ignoraMaiusculasEAcentosEEspacosExtras() {
        var r = Conferencia.conferir(List.of("Currículo  do   proponente"), PRAZO, List.of(doc("curriculo do proponente ", null)));
        assertEquals(Situacao.OK, r.itens().get(0).situacao());
    }
}

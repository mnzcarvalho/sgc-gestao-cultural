package br.edu.aesa.sgc.projeto;

import br.edu.aesa.sgc.catalogo.Opcao;
import br.edu.aesa.sgc.catalogo.TipoOpcao;
import br.edu.aesa.sgc.contato.Contato;
import br.edu.aesa.sgc.documento.Documento;
import br.edu.aesa.sgc.edital.Conferencia;
import br.edu.aesa.sgc.usuario.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static br.edu.aesa.sgc.projeto.ProjetoDominioTest.contato;
import static br.edu.aesa.sgc.projeto.ProjetoDominioTest.usuario;
import static org.junit.jupiter.api.Assertions.*;

/** Regras de visibilidade de documentos, Integrante, Opcao, Contato e Conferencia, sem Spring. */
class IntegranteDocumentoOpcaoTest {

    Usuario ana, bruno, carla;
    Projeto projeto;
    Integrante deCarla;       // pessoa com login
    Integrante contatoDaAna;  // pessoa da agenda da Ana
    Opcao categoria;

    @BeforeEach
    void preparar() {
        ana = usuario(1, "Ana");
        bruno = usuario(2, "Bruno");
        carla = usuario(3, "Carla");
        projeto = new Projeto("Festival", null, null);
        deCarla = projeto.garantirIntegrante(carla);
        contatoDaAna = projeto.adicionarContato(contato(50, ana, "Fulano"));
        categoria = new Opcao("RG", TipoOpcao.CATEGORIA_DOC, null);
    }

    private Documento doc(Integrante dono) {
        return new Documento(projeto, dono, categoria, "rg.pdf", "x.pdf", "application/pdf", 1, null, LocalDateTime.now());
    }

    // ---------- Documento.visivelPara ----------

    @Test
    void documentoDePessoaComLoginGestorVe() {
        assertTrue(doc(deCarla).visivelPara(2L, true));
    }

    @Test
    void documentoDePessoaComLoginColaboradorNaoDonoNaoVe() {
        assertFalse(doc(deCarla).visivelPara(2L, false));
    }

    @Test
    void documentoDePessoaComLoginODonoVeMesmoSemSerGestor() {
        assertTrue(doc(deCarla).visivelPara(3L, false));
    }

    @Test
    void documentoDeContatoSoOCadastradorVeMesmoSendoGestorDeOutro() {
        Documento d = doc(contatoDaAna);
        assertTrue(d.visivelPara(1L, true));
        assertTrue(d.visivelPara(1L, false));
        assertFalse(d.visivelPara(2L, true));
        assertFalse(d.visivelPara(2L, false));
    }

    @Test
    void documentoDeContatoNaoEhVisivelParaUsuarioNulo() {
        assertFalse(doc(contatoDaAna).visivelPara(null, true));
    }

    // ---------- Integrante ----------

    @Test
    void nomeEEmailVemDoUsuarioQuandoTemLogin() {
        assertEquals("Carla", deCarla.getNome());
        assertEquals("carla@teste.com", deCarla.getEmail());
        assertTrue(deCarla.temLogin());
        assertNull(deCarla.getTelefone());
        assertNull(deCarla.getObservacao());
    }

    @Test
    void nomeEEmailVemDoContatoQuandoNaoTemLogin() {
        Contato c = contato(60, ana, "Beltrano");
        c.atualizar("Beltrano", "belt@teste.com", "8199999", "obs");
        Integrante i = projeto.adicionarContato(c);
        assertEquals("Beltrano", i.getNome());
        assertEquals("belt@teste.com", i.getEmail());
        assertEquals("8199999", i.getTelefone());
        assertEquals("obs", i.getObservacao());
        assertFalse(i.temLogin());
    }

    @Test
    void ehUsuarioSoParaOProprioUsuario() {
        assertTrue(deCarla.ehUsuario(3L));
        assertFalse(deCarla.ehUsuario(1L));
        assertFalse(deCarla.ehUsuario(null));
        assertFalse(contatoDaAna.ehUsuario(1L));
    }

    @Test
    void ehContatoDeSoParaODonoDoContato() {
        assertTrue(contatoDaAna.ehContatoDe(1L));
        assertFalse(contatoDaAna.ehContatoDe(2L));
        assertFalse(contatoDaAna.ehContatoDe(null));
        assertFalse(deCarla.ehContatoDe(3L));
    }

    @Test
    void definirFuncoesSubstituiAsAnteriores() {
        Opcao musico = new Opcao("Músico", TipoOpcao.FUNCAO, null);
        Opcao fotografo = new Opcao("Fotógrafo", TipoOpcao.FUNCAO, null);
        deCarla.definirFuncoes(List.of(musico));
        deCarla.definirFuncoes(List.of(fotografo));
        assertEquals(1, deCarla.getFuncoes().size());
        assertTrue(deCarla.getFuncoes().contains(fotografo));
        deCarla.definirFuncoes(List.of());
        assertTrue(deCarla.getFuncoes().isEmpty());
    }

    // ---------- Opcao ----------

    @Test
    void opcaoSemDonoEhPadraoENaoEhDeNinguem() {
        Opcao padrao = new Opcao("RG", TipoOpcao.CATEGORIA_DOC, null);
        assertTrue(padrao.ehPadrao());
        assertFalse(padrao.ehDe(1L));
        assertFalse(padrao.ehDe(null));
    }

    @Test
    void opcaoComDonoSoEhDoDono() {
        Opcao minha = new Opcao("Meu tipo", TipoOpcao.CATEGORIA_DOC, ana);
        assertFalse(minha.ehPadrao());
        assertTrue(minha.ehDe(1L));
        assertFalse(minha.ehDe(2L));
        assertFalse(minha.ehDe(null));
    }

    // ---------- Contato ----------

    @Test
    void contatoEhDeSoDoDono() {
        Contato c = contato(70, ana, "Alguém");
        assertTrue(c.ehDe(1L));
        assertFalse(c.ehDe(2L));
        assertFalse(c.ehDe(null));
    }

    @Test
    void contatoSemIdDeDonoNaoEhDeNinguem() {
        Contato c = new Contato(new Usuario("Sem id", "s@teste.com", "h"), "Alguém", null, null, null);
        assertFalse(c.ehDe(1L));
        assertFalse(c.ehDe(null));
    }

    // ---------- Conferencia ----------

    @Test
    void conferenciaComListaVaziaNaoEstaPronta() {
        var r = Conferencia.conferir(List.of(), LocalDate.of(2030, 1, 1), List.of());
        assertTrue(r.itens().isEmpty());
        assertFalse(r.pronto());
        assertEquals(0, r.quantos(Conferencia.Situacao.OK));
    }

    @Test
    void conferenciaSemNenhumDocumentoEnviadoTemTudoFaltando() {
        var r = Conferencia.conferir(List.of("RG", "CV"), LocalDate.of(2030, 1, 1), List.of());
        assertEquals(2, r.quantos(Conferencia.Situacao.FALTANDO));
        assertFalse(r.pronto());
    }

    @Test
    void conferenciaIgnoraMaiusculasEAcentos() {
        var r = Conferencia.conferir(List.of("Currículo"), LocalDate.of(2030, 1, 1),
                List.of(new Documento(projeto, deCarla, new Opcao("CURRICULO", TipoOpcao.CATEGORIA_DOC, null),
                        "cv.pdf", "cv.pdf", "application/pdf", 1, null, LocalDateTime.now())));
        assertTrue(r.pronto());
    }
}

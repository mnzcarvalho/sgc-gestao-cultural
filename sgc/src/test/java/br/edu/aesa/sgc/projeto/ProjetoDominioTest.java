package br.edu.aesa.sgc.projeto;

import br.edu.aesa.sgc.contato.Contato;
import br.edu.aesa.sgc.usuario.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

/** Regras do agregado Projeto sem Spring nem banco (os ids são colocados por reflexão). */
class ProjetoDominioTest {

    Usuario ana, bruno;
    Projeto projeto;

    static Usuario usuario(long id, String nome) {
        Usuario u = new Usuario(nome, nome.toLowerCase() + "@teste.com", "hash");
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }

    static Contato contato(long id, Usuario dono, String nome) {
        Contato c = new Contato(dono, nome, null, null, null);
        ReflectionTestUtils.setField(c, "id", id);
        return c;
    }

    @BeforeEach
    void preparar() {
        ana = usuario(1, "Ana");
        bruno = usuario(2, "Bruno");
        projeto = new Projeto("Festival", null, null);
    }

    private void numerar(Projeto p) {
        long n = 100;
        for (Participacao pa : p.getParticipacoes()) {
            ReflectionTestUtils.setField(pa, "id", n++);
        }
    }

    @Test
    void mesmoPapelDuasVezesEhRecusado() {
        projeto.adicionarPessoa(bruno, Papel.GERENTE);
        assertThrows(RegraDeNegocioException.class, () -> projeto.adicionarPessoa(bruno, Papel.GERENTE));
        assertEquals(1, projeto.getParticipacoes().size());
    }

    @Test
    void papeisDiferentesParaMesmaPessoaSaoAceitos() {
        projeto.adicionarPessoa(bruno, Papel.GERENTE);
        projeto.adicionarPessoa(bruno, Papel.COLABORADOR);
        assertTrue(projeto.temPapel(2L, Papel.GERENTE));
        assertTrue(projeto.temPapel(2L, Papel.COLABORADOR));
        assertEquals(2, projeto.getParticipacoes().size());
    }

    @Test
    void criaUmUnicoIntegrantePorUsuarioMesmoComVariosPapeis() {
        projeto.adicionarPessoa(bruno, Papel.GERENTE);
        projeto.adicionarPessoa(bruno, Papel.COLABORADOR);
        assertEquals(1, projeto.getIntegrantes().size());
        assertTrue(projeto.integranteDoUsuario(2L).isPresent());
    }

    @Test
    void removerParticipacaoDoCriadorEhRecusado() {
        projeto.adicionarPessoa(ana, Papel.CRIADOR);
        numerar(projeto);
        Long id = projeto.getParticipacoes().get(0).getId();
        assertThrows(RegraDeNegocioException.class, () -> projeto.removerParticipacao(id));
        assertTrue(projeto.temPapel(1L, Papel.CRIADOR));
    }

    @Test
    void removerParticipacaoInexistenteEhRecusado() {
        projeto.adicionarPessoa(ana, Papel.CRIADOR);
        numerar(projeto);
        assertThrows(RegraDeNegocioException.class, () -> projeto.removerParticipacao(999L));
    }

    @Test
    void removerParticipacaoValidaRemoveSoEla() {
        projeto.adicionarPessoa(ana, Papel.CRIADOR);
        projeto.adicionarPessoa(bruno, Papel.GERENTE);
        projeto.adicionarPessoa(bruno, Papel.COLABORADOR);
        numerar(projeto);
        Long idGerente = projeto.getParticipacoes().stream()
                .filter(p -> p.getPapel() == Papel.GERENTE).findFirst().orElseThrow().getId();

        projeto.removerParticipacao(idGerente);

        assertFalse(projeto.temPapel(2L, Papel.GERENTE));
        assertTrue(projeto.temPapel(2L, Papel.COLABORADOR));
        assertEquals(2, projeto.getParticipacoes().size());
    }

    @Test
    void removerOUltimoPapelMantemOIntegranteMasTiraOAcesso() {
        projeto.adicionarPessoa(ana, Papel.CRIADOR);
        projeto.adicionarPessoa(bruno, Papel.COLABORADOR);
        numerar(projeto);
        Long id = projeto.getParticipacoes().get(1).getId();

        projeto.removerParticipacao(id);

        assertFalse(projeto.participa(2L));
        assertTrue(projeto.integranteDoUsuario(2L).isPresent());
    }

    @Test
    void adicionarMesmoContatoDuasVezesEhRecusado() {
        Contato c = contato(50, ana, "Fulano");
        projeto.adicionarContato(c);
        assertThrows(RegraDeNegocioException.class, () -> projeto.adicionarContato(c));
        assertEquals(1, projeto.getIntegrantes().size());
    }

    @Test
    void contatosDiferentesPodemEntrar() {
        projeto.adicionarContato(contato(50, ana, "Fulano"));
        projeto.adicionarContato(contato(51, ana, "Beltrano"));
        assertEquals(2, projeto.getIntegrantes().size());
    }

    @Test
    void removerContatoDeIntegranteComLoginEhRecusado() {
        projeto.adicionarPessoa(bruno, Papel.GERENTE);
        Integrante comLogin = projeto.integranteDoUsuario(2L).orElseThrow();
        ReflectionTestUtils.setField(comLogin, "id", 77L);
        assertThrows(RegraDeNegocioException.class, () -> projeto.removerContato(77L));
        assertEquals(1, projeto.getIntegrantes().size());
    }

    @Test
    void removerContatoInexistenteEhRecusadoEExistenteRemove() {
        Integrante i = projeto.adicionarContato(contato(50, ana, "Fulano"));
        ReflectionTestUtils.setField(i, "id", 8L);
        assertThrows(RegraDeNegocioException.class, () -> projeto.removerContato(9L));
        projeto.removerContato(8L);
        assertTrue(projeto.getIntegrantes().isEmpty());
    }

    @Test
    void gestorEhCriadorOuGerenteNuncaColaborador() {
        Usuario carla = usuario(3, "Carla");
        Usuario eva = usuario(4, "Eva");
        projeto.adicionarPessoa(ana, Papel.CRIADOR);
        projeto.adicionarPessoa(bruno, Papel.GERENTE);
        projeto.adicionarPessoa(carla, Papel.COLABORADOR);

        assertTrue(projeto.ehGestor(1L));
        assertTrue(projeto.ehGestor(2L));
        assertFalse(projeto.ehGestor(3L));
        assertFalse(projeto.ehGestor(eva.getId()));
        assertTrue(projeto.participa(3L));
        assertFalse(projeto.participa(4L));
        assertFalse(projeto.temPapel(3L, Papel.GERENTE));
    }

    @Test
    void garantirIntegranteEhIdempotente() {
        Integrante primeiro = projeto.garantirIntegrante(ana);
        Integrante segundo = projeto.garantirIntegrante(ana);
        assertSame(primeiro, segundo);
        assertEquals(1, projeto.getIntegrantes().size());
    }

    @Test
    void garantirIntegranteReconheceOutraInstanciaDoMesmoUsuario() {
        Integrante primeiro = projeto.garantirIntegrante(ana);
        Integrante segundo = projeto.garantirIntegrante(usuario(1, "Ana"));
        assertSame(primeiro, segundo);
    }

    @Test
    void integranteBuscaPorIdNuloOuDesconhecidoNaoAcha() {
        Integrante i = projeto.garantirIntegrante(ana);
        ReflectionTestUtils.setField(i, "id", 5L);
        assertTrue(projeto.integrante(5L).isPresent());
        assertTrue(projeto.integrante(null).isEmpty());
        assertTrue(projeto.integrante(6L).isEmpty());
    }
}

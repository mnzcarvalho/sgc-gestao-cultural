package br.edu.aesa.sgc.projeto;

import br.edu.aesa.sgc.usuario.Usuario;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ProjetoTest {

    private Projeto novoProjeto() {
        return new Projeto("Festival de Rua", "Edição 2027", null);
    }

    @Test
    void mesmaPessoaPodeTerPapeisDiferentesNoMesmoProjeto() {
        Projeto projeto = novoProjeto();
        Usuario ana = new Usuario("Ana", "ana@exemplo.com", "hash");

        projeto.adicionarPessoa(ana, Papel.GERENTE);
        projeto.adicionarPessoa(ana, Papel.COLABORADOR);

        assertEquals(2, projeto.getParticipacoes().size());
    }

    @Test
    void naoPermiteRepetirOMesmoPapelParaAMesmaPessoa() {
        Projeto projeto = novoProjeto();
        Usuario ana = new Usuario("Ana", "ana@exemplo.com", "hash");

        projeto.adicionarPessoa(ana, Papel.GERENTE);

        assertThrows(IllegalArgumentException.class,
                () -> projeto.adicionarPessoa(ana, Papel.GERENTE));
    }
}

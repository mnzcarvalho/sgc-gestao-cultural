package br.edu.aesa.sgc;

import br.edu.aesa.sgc.catalogo.Opcao;
import br.edu.aesa.sgc.catalogo.OpcaoRepository;
import br.edu.aesa.sgc.catalogo.TipoOpcao;
import br.edu.aesa.sgc.projeto.Integrante;
import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.usuario.Usuario;

import java.util.Set;

/** Atalhos para montar cenários de teste. */
public final class TestesApoio {

    private TestesApoio() { }

    /** A categoria padrão com este nome; se não existir, cria uma (some no fim do teste, que desfaz a transação). */
    public static Opcao categoria(OpcaoRepository opcoes, String nome) {
        return opcao(opcoes, TipoOpcao.CATEGORIA_DOC, nome);
    }

    public static Opcao funcao(OpcaoRepository opcoes, String nome) {
        return opcao(opcoes, TipoOpcao.FUNCAO, nome);
    }

    private static Opcao opcao(OpcaoRepository opcoes, TipoOpcao tipo, String nome) {
        return opcoes.visiveis(tipo, Set.of(-1L)).stream()
                .filter(o -> o.getNome().equals(nome))
                .findFirst()
                .orElseGet(() -> opcoes.save(new Opcao(nome, tipo, null)));
    }

    /** O integrante de uma pessoa com login dentro do projeto. */
    public static Integrante integrante(Projeto projeto, Usuario usuario) {
        return projeto.integranteDoUsuario(usuario.getId()).orElseThrow();
    }
}

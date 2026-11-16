package br.edu.aesa.sgc.agenda;

import br.edu.aesa.sgc.catalogo.Opcao;
import br.edu.aesa.sgc.catalogo.OpcaoRepository;
import br.edu.aesa.sgc.catalogo.TipoOpcao;
import br.edu.aesa.sgc.contato.Contato;
import br.edu.aesa.sgc.contato.ContatoRepository;
import br.edu.aesa.sgc.documento.Documento;
import br.edu.aesa.sgc.documento.DocumentoRepository;
import br.edu.aesa.sgc.projeto.Integrante;
import br.edu.aesa.sgc.projeto.Papel;
import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.projeto.ProjetoRepository;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** Cenário comum: Ana (criadora), Bruno (gerente), Carla (colaboradora), Eva (de fora). */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
abstract class BaseAgenda {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired ContatoRepository contatos;
    @Autowired OpcaoRepository opcoes;
    @Autowired DocumentoRepository documentos;
    @Autowired EntityManager em;

    Usuario ana, bruno, carla, eva;
    Projeto projeto;

    @BeforeEach
    void prepararBase() {
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
        bruno = usuarios.save(new Usuario("Bruno", "bruno@teste.com", "hash"));
        carla = usuarios.save(new Usuario("Carla", "carla@teste.com", "hash"));
        eva = usuarios.save(new Usuario("Eva", "eva@teste.com", "hash"));
        projeto = new Projeto("Festival", null, null);
        projeto.adicionarPessoa(ana, Papel.CRIADOR);
        projeto.adicionarPessoa(bruno, Papel.GERENTE);
        projeto.adicionarPessoa(carla, Papel.COLABORADOR);
        projeto = projetos.saveAndFlush(projeto);
    }

    Contato contato(Usuario dono, String nome) {
        return contatos.save(new Contato(dono, nome, null, null, null));
    }

    Opcao funcao(Usuario dono, String nome) {
        return opcoes.save(new Opcao(nome, TipoOpcao.FUNCAO, dono));
    }

    Opcao categoriaPropria(Usuario dono, String nome) {
        return opcoes.save(new Opcao(nome, TipoOpcao.CATEGORIA_DOC, dono));
    }

    /** Coloca o contato direto na equipe (sem passar pela tela). */
    Integrante naEquipe(Projeto p, Contato c) {
        Integrante i = p.adicionarContato(c);
        projetos.flush();
        return i;
    }

    Documento documentoDe(Projeto p, Integrante dono, Opcao categoria, String arquivo) {
        return documentos.saveAndFlush(new Documento(p, dono, categoria, arquivo, "arq-" + arquivo + System.nanoTime(),
                "application/pdf", 1, null, LocalDateTime.now()));
    }

    /** Grava tudo e esvazia o cache, para a requisição ver o banco como numa chamada real. */
    void limparCache() {
        em.flush();
        em.clear();
    }

    Projeto recarregar() {
        return projetos.findVisivel(projeto.getId(), ana.getId()).orElseThrow();
    }
}

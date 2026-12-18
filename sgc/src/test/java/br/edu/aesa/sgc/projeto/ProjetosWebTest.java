package br.edu.aesa.sgc.projeto;

import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** RF-02: projetos, e a regra de que cada pessoa vê apenas os projetos em que participa. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProjetosWebTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;

    Usuario ana;
    Usuario bruno;
    Usuario carla;

    @BeforeEach
    void criarPessoas() {
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
        bruno = usuarios.save(new Usuario("Bruno", "bruno@teste.com", "hash"));
        carla = usuarios.save(new Usuario("Carla", "carla@teste.com", "hash"));
    }

    private Projeto projetoDe(Usuario criador, String nome) {
        Projeto p = new Projeto(nome, null, null);
        p.adicionarPessoa(criador, Papel.CRIADOR);
        return projetos.save(p);
    }

    @Test
    @WithMockUser("ana@teste.com")
    void homeMostraMenuLateralENomeDaPessoa() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("Projetos"),
                        org.hamcrest.Matchers.containsString("Pessoas"),
                        org.hamcrest.Matchers.containsString("Histórico"),
                        org.hamcrest.Matchers.containsString("Minha conta"),
                        org.hamcrest.Matchers.containsString("Ana"))));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void criarProjetoTornaQuemCriouOCriador() throws Exception {
        mvc.perform(post("/projetos").with(csrf())
                        .param("nome", "  Festival de Rua ").param("descricao", "Edição 2027").param("prazoFinal", "2027-03-15"))
                .andExpect(status().is3xxRedirection());

        var lista = projetos.findDoUsuario(ana.getId());
        assertEquals(1, lista.size());
        assertEquals("Festival de Rua", lista.get(0).getNome());
        assertTrue(lista.get(0).temPapel(ana.getId(), Papel.CRIADOR));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void projetoSemNomeEhRecusado() throws Exception {
        mvc.perform(post("/projetos").with(csrf()).param("nome", " "))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("projetoForm", "nome"));
        assertTrue(projetos.findDoUsuario(ana.getId()).isEmpty());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void listaMostraSomenteProjetosDeQuemParticipa() throws Exception {
        projetoDe(ana, "Projeto da Ana");
        projetoDe(bruno, "Projeto do Bruno");

        mvc.perform(get("/projetos"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Projeto da Ana")))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Projeto do Bruno"))));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void quemNaoParticipaNaoAcessaOProjetoNemParaVerNemParaEditar() throws Exception {
        Projeto doBruno = projetoDe(bruno, "Projeto do Bruno");

        mvc.perform(get("/projetos/" + doBruno.getId())).andExpect(status().isNotFound());
        mvc.perform(get("/projetos/" + doBruno.getId() + "/editar")).andExpect(status().isNotFound());
        mvc.perform(post("/projetos/" + doBruno.getId()).with(csrf()).param("nome", "Invadido"))
                .andExpect(status().isNotFound());
        assertEquals("Projeto do Bruno", projetos.findById(doBruno.getId()).orElseThrow().getNome());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void participanteVeOProjetoEAEquipe() throws Exception {
        Projeto p = projetoDe(ana, "Festival");
        p.adicionarPessoa(bruno, Papel.COLABORADOR);
        projetos.flush();

        mvc.perform(get("/projetos/" + p.getId() + "/equipe"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("Bruno"),
                        org.hamcrest.Matchers.containsString("COLABORADOR"))));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void criadorEditaOProjeto() throws Exception {
        Projeto p = projetoDe(ana, "Nome antigo");

        mvc.perform(post("/projetos/" + p.getId()).with(csrf()).param("nome", "Nome novo").param("descricao", "Nova"))
                .andExpect(redirectedUrl("/projetos/" + p.getId()));

        assertEquals("Nome novo", projetos.findById(p.getId()).orElseThrow().getNome());
    }

    @Test
    @WithMockUser("carla@teste.com")
    void gerenteEColaboradorNaoEditamInformacoesDoProjeto() throws Exception {
        Projeto p = projetoDe(ana, "Nome original");
        p.adicionarPessoa(carla, Papel.GERENTE);
        projetos.flush();

        mvc.perform(get("/projetos/" + p.getId()/*só leitura*/)).andExpect(status().isOk());
        mvc.perform(get("/projetos/" + p.getId() + "/editar")).andExpect(status().isForbidden());
        mvc.perform(post("/projetos/" + p.getId()).with(csrf()).param("nome", "Alterado"))
                .andExpect(status().isForbidden());
        assertEquals("Nome original", projetos.findById(p.getId()).orElseThrow().getNome());
    }
}

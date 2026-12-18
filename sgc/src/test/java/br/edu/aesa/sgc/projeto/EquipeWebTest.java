package br.edu.aesa.sgc.projeto;

import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Equipe do projeto: adicionar pessoas, vários papéis, remover, e a página Pessoas. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class EquipeWebTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;

    Usuario ana, bruno, carla;
    Projeto projeto;

    @BeforeEach
    void preparar() {
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
        bruno = usuarios.save(new Usuario("Bruno", "bruno@teste.com", "hash"));
        carla = usuarios.save(new Usuario("Carla", "carla@teste.com", "hash"));
        projeto = new Projeto("Festival", null, null);
        projeto.adicionarPessoa(ana, Papel.CRIADOR);
        projeto = projetos.saveAndFlush(projeto);
    }

    private Projeto recarregar() {
        return projetos.findVisivel(projeto.getId(), ana.getId()).orElseThrow();
    }

    @Test
    @WithMockUser("ana@teste.com")
    void criadorAdicionaPessoaJaCadastrada() throws Exception {
        mvc.perform(post("/projetos/" + projeto.getId() + "/equipe").with(csrf())
                        .param("email", "Bruno@Teste.com").param("papel", "COLABORADOR"))
                .andExpect(redirectedUrl("/projetos/" + projeto.getId() + "/equipe"))
                .andExpect(flash().attributeExists("msg"));

        assertTrue(recarregar().temPapel(bruno.getId(), Papel.COLABORADOR));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void mesmaPessoaPodeTerDoisPapeisMasNaoORepetido() throws Exception {
        String url = "/projetos/" + projeto.getId() + "/equipe";
        mvc.perform(post(url).with(csrf()).param("email", "bruno@teste.com").param("papel", "GERENTE"));
        mvc.perform(post(url).with(csrf()).param("email", "bruno@teste.com").param("papel", "COLABORADOR"))
                .andExpect(flash().attributeExists("msg"));
        mvc.perform(post(url).with(csrf()).param("email", "bruno@teste.com").param("papel", "GERENTE"))
                .andExpect(flash().attributeExists("erro"));

        Projeto p = recarregar();
        assertTrue(p.temPapel(bruno.getId(), Papel.GERENTE));
        assertTrue(p.temPapel(bruno.getId(), Papel.COLABORADOR));
        assertEquals(3, p.getParticipacoes().size());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void emailNaoCadastradoEhRecusado() throws Exception {
        mvc.perform(post("/projetos/" + projeto.getId() + "/equipe").with(csrf())
                        .param("email", "ninguem@teste.com").param("papel", "COLABORADOR"))
                .andExpect(flash().attributeExists("erro"));
        assertEquals(1, recarregar().getParticipacoes().size());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void naoDaParaAtribuirOPapelDeCriador() throws Exception {
        mvc.perform(post("/projetos/" + projeto.getId() + "/equipe").with(csrf())
                        .param("email", "bruno@teste.com").param("papel", "CRIADOR"))
                .andExpect(flash().attributeExists("erro"));
        assertFalse(recarregar().temPapel(bruno.getId(), Papel.CRIADOR));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void criadorRemoveUmPapelMasNaoOSeuProprio() throws Exception {
        projeto = recarregar();
        projeto.adicionarPessoa(bruno, Papel.GERENTE);
        projetos.flush();
        projeto = recarregar();
        Long idBruno = projeto.getParticipacoes().stream().filter(p -> p.getPapel() == Papel.GERENTE).findFirst().orElseThrow().getId();
        Long idAna = projeto.getParticipacoes().stream().filter(p -> p.getPapel() == Papel.CRIADOR).findFirst().orElseThrow().getId();

        mvc.perform(post("/projetos/" + projeto.getId() + "/equipe/" + idAna + "/remover").with(csrf()))
                .andExpect(flash().attributeExists("erro"));
        mvc.perform(post("/projetos/" + projeto.getId() + "/equipe/" + idBruno + "/remover").with(csrf()))
                .andExpect(flash().attributeExists("msg"));

        projetos.flush();
        Projeto p = recarregar();
        assertTrue(p.temPapel(ana.getId(), Papel.CRIADOR));
        assertFalse(p.temPapel(bruno.getId(), Papel.GERENTE));
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void gerenteNaoMexeNaEquipe() throws Exception {
        projeto = recarregar();
        projeto.adicionarPessoa(bruno, Papel.GERENTE);
        projetos.flush();

        mvc.perform(post("/projetos/" + projeto.getId() + "/equipe").with(csrf())
                        .param("email", "carla@teste.com").param("papel", "COLABORADOR"))
                .andExpect(status().isForbidden());
        assertFalse(projetos.findVisivel(projeto.getId(), ana.getId()).orElseThrow().temPapel(carla.getId(), Papel.COLABORADOR));
    }

    @Test
    @WithMockUser("carla@teste.com")
    void quemNaoParticipaNaoMexeNaEquipe() throws Exception {
        mvc.perform(post("/projetos/" + projeto.getId() + "/equipe").with(csrf())
                        .param("email", "carla@teste.com").param("papel", "GERENTE"))
                .andExpect(status().isNotFound());
        assertFalse(recarregar().temPapel(carla.getId(), Papel.GERENTE));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void paginaPessoasMostraSoQuemDivideProjetoComVoce() throws Exception {
        projeto = recarregar();
        projeto.adicionarPessoa(bruno, Papel.COLABORADOR);
        projetos.flush();
        // Carla existe, mas não participa de nenhum projeto da Ana.

        mvc.perform(get("/pessoas"))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Bruno")))
                .andExpect(content().string(Matchers.not(Matchers.containsString("Carla"))));
    }
}

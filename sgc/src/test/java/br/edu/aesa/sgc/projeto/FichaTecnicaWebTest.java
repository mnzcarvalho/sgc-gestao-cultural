package br.edu.aesa.sgc.projeto;

import br.edu.aesa.sgc.contato.Contato;
import br.edu.aesa.sgc.contato.ContatoRepository;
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

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Ficha técnica: mini currículo de quem tem login e da agenda, ordem da equipe e privacidade das agendas. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FichaTecnicaWebTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired ContatoRepository contatos;

    Usuario ana, bruno;
    Projeto projeto;
    Contato ze;

    @BeforeEach
    void preparar() {
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
        bruno = usuarios.save(new Usuario("Bruno", "bruno@teste.com", "hash"));
        ze = contatos.save(new Contato(ana, "Zé Cinegrafista", null, null, null));
        ze.definirPerfil("Cinegrafista há 10 anos, trabalhou no Festival de Inverno de Garanhuns.", "https://ze.exemplo.com");
        Projeto p = new Projeto("Festival", null, null);
        p.adicionarPessoa(ana, Papel.CRIADOR);
        p.adicionarPessoa(bruno, Papel.GERENTE);
        p.adicionarContato(ze);
        projeto = projetos.saveAndFlush(p);
    }

    @Test
    @WithMockUser("ana@teste.com")
    void perfilDaContaEDaAgendaAparecemNaFicha() throws Exception {
        mvc.perform(post("/conta/perfil").with(csrf())
                        .param("miniCurriculo", "Produtora cultural em Recife desde 2015.")
                        .param("linkPortfolio", "https://ana.exemplo.com"))
                .andExpect(redirectedUrl("/conta"))
                .andExpect(flash().attributeExists("msg"));
        assertEquals("https://ana.exemplo.com", usuarios.findByEmail("ana@teste.com").orElseThrow().getLinkPortfolio());

        mvc.perform(get("/projetos/" + projeto.getId() + "/ficha-tecnica"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Produtora cultural em Recife desde 2015.")))
                .andExpect(content().string(containsString("Festival de Inverno de Garanhuns")))
                .andExpect(content().string(containsString("https://ze.exemplo.com")))
                .andExpect(content().string(containsString("Escreva pelo lápis.")));   // Bruno sem currículo
    }

    @Test
    @WithMockUser("ana@teste.com")
    void linkQueNaoEhHttpEhRecusado() throws Exception {
        mvc.perform(post("/conta/perfil").with(csrf()).param("linkPortfolio", "javascript:alert(1)"))
                .andExpect(flash().attributeExists("erro"));
        assertNull(usuarios.findByEmail("ana@teste.com").orElseThrow().getLinkPortfolio());

        mvc.perform(post("/contatos/" + ze.getId()).with(csrf())
                        .param("nome", "Zé").param("linkPortfolio", "javascript:alert(1)"))
                .andExpect(status().isOk())   // volta ao formulário com erro
                .andExpect(content().string(containsString("O link precisa começar com http:// ou https://")));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void editarContatoGuardaMiniCurriculo() throws Exception {
        mvc.perform(post("/contatos/" + ze.getId()).with(csrf()).param("nome", "Zé Cinegrafista")
                        .param("miniCurriculo", "Novo texto.").param("linkPortfolio", ""))
                .andExpect(redirectedUrl("/pessoas/perfil/" + ze.getId()));
        Contato c = contatos.findById(ze.getId()).orElseThrow();
        assertEquals("Novo texto.", c.getMiniCurriculo());
        assertNull(c.getLinkPortfolio());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void contatoDaAgendaDaAnaNaoApareceParaOBruno() throws Exception {
        mvc.perform(get("/projetos/" + projeto.getId() + "/ficha-tecnica"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Zé Cinegrafista"))))
                .andExpect(content().string(not(containsString("Garanhuns"))))
                .andExpect(content().string(containsString("Sem mini currículo.")));
    }

    @Test
    @WithMockUser("carla@teste.com")
    void quemNaoParticipaNaoVe() throws Exception {
        usuarios.save(new Usuario("Carla", "carla@teste.com", "hash"));
        mvc.perform(get("/projetos/" + projeto.getId() + "/ficha-tecnica")).andExpect(status().isNotFound());
    }
}

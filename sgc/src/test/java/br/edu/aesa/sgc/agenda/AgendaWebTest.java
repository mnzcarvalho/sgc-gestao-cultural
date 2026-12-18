package br.edu.aesa.sgc.agenda;

import br.edu.aesa.sgc.contato.Contato;
import br.edu.aesa.sgc.projeto.Integrante;
import br.edu.aesa.sgc.projeto.IntegranteRepository;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;

import static br.edu.aesa.sgc.TestesApoio.categoria;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Agenda particular: pessoas sem login que só o dono vê. */
class AgendaWebTest extends BaseAgenda {

    @Autowired IntegranteRepository integrantes;

    private long total() {
        return contatos.count();
    }

    @Test
    @WithMockUser("ana@teste.com")
    void criaContatoSoComNome() throws Exception {
        long antes = total();
        mvc.perform(post("/contatos").with(csrf()).param("nome", "  Zeca   da  Silva "))
                .andExpect(redirectedUrl("/pessoas"))
                .andExpect(flash().attributeExists("msg"));

        assertEquals(antes + 1, total());
        Contato c = contatos.daAgendaDe(ana.getId()).get(0);
        assertEquals("Zeca da Silva", c.getNome());
        assertNull(c.getEmail());
        assertNull(c.getTelefone());
        assertNull(c.getObservacao());
        assertTrue(c.ehDe(ana.getId()));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void criaContatoComTodosOsCampos() throws Exception {
        mvc.perform(post("/contatos").with(csrf()).param("nome", "Zeca").param("email", "zeca@x.com")
                .param("telefone", "(11) 99999-0000").param("observacao", "Faz som"));

        Contato c = contatos.daAgendaDe(ana.getId()).get(0);
        assertEquals("zeca@x.com", c.getEmail());
        assertEquals("(11) 99999-0000", c.getTelefone());
        assertEquals("Faz som", c.getObservacao());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void nomeVazioEEmailInvalidoSaoRecusados() throws Exception {
        long antes = total();
        mvc.perform(post("/contatos").with(csrf()).param("nome", "   "))
                .andExpect(status().isOk())
                .andExpect(view().name("contato-form"))
                .andExpect(model().attributeHasFieldErrors("contatoForm", "nome"));
        mvc.perform(post("/contatos").with(csrf()).param("nome", "Zeca").param("email", "isto-nao-e-email"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("contatoForm", "email"));
        assertEquals(antes, total());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void limitesDeTamanhoSaoRespeitados() throws Exception {
        long antes = total();
        // exatamente no limite: aceita
        mvc.perform(post("/contatos").with(csrf()).param("nome", "n".repeat(120)).param("telefone", "1".repeat(40))
                .param("observacao", "o".repeat(400))).andExpect(redirectedUrl("/pessoas"));
        assertEquals(antes + 1, total());

        // um acima do limite: recusa
        mvc.perform(post("/contatos").with(csrf()).param("nome", "n".repeat(121)))
                .andExpect(model().attributeHasFieldErrors("contatoForm", "nome"));
        mvc.perform(post("/contatos").with(csrf()).param("nome", "Zeca").param("telefone", "1".repeat(41)))
                .andExpect(model().attributeHasFieldErrors("contatoForm", "telefone"));
        mvc.perform(post("/contatos").with(csrf()).param("nome", "Zeca").param("observacao", "o".repeat(401)))
                .andExpect(model().attributeHasFieldErrors("contatoForm", "observacao"));
        String emailLongo = "a@" + "b".repeat(60) + "." + "c".repeat(60) + "." + "d".repeat(60) + ".com";
        assertTrue(emailLongo.length() > 160);
        mvc.perform(post("/contatos").with(csrf()).param("nome", "Zeca").param("email", emailLongo))
                .andExpect(model().attributeHasFieldErrors("contatoForm", "email"));
        assertEquals(antes + 1, total());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void paginaPessoasMostraSoAAgendaDeQuemEstaLogado() throws Exception {
        contato(ana, "Zeca Daana");
        contato(bruno, "Yara Dobruno");

        mvc.perform(get("/pessoas"))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Zeca Daana")))
                .andExpect(content().string(Matchers.not(Matchers.containsString("Yara Dobruno"))));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void editaContatoProprio() throws Exception {
        Contato c = contato(ana, "Zeca");
        mvc.perform(get("/contatos/" + c.getId() + "/editar")).andExpect(status().isOk());

        mvc.perform(post("/contatos/" + c.getId()).with(csrf()).param("nome", "Zeca Novo")
                        .param("email", "novo@x.com").param("telefone", "").param("observacao", " obs "))
                .andExpect(redirectedUrl("/pessoas/perfil/" + c.getId()))
                .andExpect(flash().attributeExists("msg"));

        Contato salvo = contatos.findById(c.getId()).orElseThrow();
        assertEquals("Zeca Novo", salvo.getNome());
        assertEquals("novo@x.com", salvo.getEmail());
        assertNull(salvo.getTelefone());
        assertEquals("obs", salvo.getObservacao());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void editarComDadosInvalidosNaoAltera() throws Exception {
        Contato c = contato(ana, "Zeca");
        mvc.perform(post("/contatos/" + c.getId()).with(csrf()).param("nome", ""))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("contatoForm", "nome"));
        assertEquals("Zeca", contatos.findById(c.getId()).orElseThrow().getNome());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void contatoDeOutroUsuarioEhNaoEncontrado() throws Exception {
        Contato c = contato(ana, "Zeca");
        mvc.perform(get("/contatos/" + c.getId() + "/editar")).andExpect(status().isNotFound());
        mvc.perform(post("/contatos/" + c.getId()).with(csrf()).param("nome", "Invadido")).andExpect(status().isNotFound());
        mvc.perform(post("/contatos/" + c.getId() + "/excluir").with(csrf())).andExpect(status().isNotFound());

        Contato salvo = contatos.findById(c.getId()).orElseThrow();
        assertEquals("Zeca", salvo.getNome());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void contatoInexistenteEhNaoEncontrado() throws Exception {
        mvc.perform(post("/contatos/999999/excluir").with(csrf())).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void apagaContatoSemDocumentos() throws Exception {
        Contato c = contato(ana, "Zeca");
        mvc.perform(post("/contatos/" + c.getId() + "/excluir").with(csrf()))
                .andExpect(redirectedUrl("/pessoas"))
                .andExpect(flash().attributeExists("msg"));
        assertTrue(contatos.findById(c.getId()).isEmpty());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void apagarContatoComDocumentosEhRecusado() throws Exception {
        Contato c = contato(ana, "Zeca");
        Integrante i = naEquipe(projeto, c);
        documentoDe(projeto, i, categoria(opcoes, "RG"), "zeca-rg.pdf");
        limparCache();

        mvc.perform(post("/contatos/" + c.getId() + "/excluir").with(csrf()))
                .andExpect(flash().attributeExists("erro"))
                .andExpect(flash().attributeCount(1));

        assertTrue(contatos.findById(c.getId()).isPresent());
        assertEquals(1, integrantes.findByContatoId(c.getId()).size());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void apagarContatoSemDocumentosTiraDosProjetos() throws Exception {
        Contato c = contato(ana, "Zeca");
        naEquipe(projeto, c);
        limparCache();
        assertEquals(1, integrantes.countByContatoId(c.getId()));

        mvc.perform(post("/contatos/" + c.getId() + "/excluir").with(csrf()))
                .andExpect(flash().attributeExists("msg"));
        em.flush();
        em.clear();

        assertTrue(contatos.findById(c.getId()).isEmpty());
        assertEquals(0, integrantes.countByContatoId(c.getId()));
        assertTrue(recarregar().getIntegrantes().stream().noneMatch(x -> x.getContato() != null));
    }
}

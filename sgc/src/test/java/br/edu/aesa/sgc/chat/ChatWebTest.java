package br.edu.aesa.sgc.chat;

import br.edu.aesa.sgc.projeto.Papel;
import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.projeto.ProjetoRepository;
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
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Chat do projeto e chat pessoal: quem lê, quem escreve e contagem de não lidas. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ChatWebTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired MensagemRepository mensagens;
    @Autowired ChatService chat;

    Usuario ana, bruno, eva;
    Projeto projeto;

    @BeforeEach
    void preparar() {
        ana = usuarios.save(new Usuario("Ana Lima", "ana@teste.com", "hash"));
        bruno = usuarios.save(new Usuario("Bruno", "bruno@teste.com", "hash"));
        eva = usuarios.save(new Usuario("Eva", "eva@teste.com", "hash"));
        projeto = new Projeto("Festival", null, null);
        projeto.adicionarPessoa(ana, Papel.CRIADOR);
        projeto.adicionarPessoa(bruno, Papel.COLABORADOR);
        projeto = projetos.saveAndFlush(projeto);
    }

    @Test
    @WithMockUser("ana@teste.com")
    void menuMostraChatEListaProjetosEPessoas() throws Exception {
        mvc.perform(get("/chat"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/chat\"")))
                .andExpect(content().string(containsString("Festival")))
                .andExpect(content().string(containsString("Bruno")))
                .andExpect(content().string(not(containsString("Eva"))));
    }

    @Test
    void equipeConversaNoChatDoProjeto() throws Exception {
        mvc.perform(post("/chat/projetos/" + projeto.getId()).with(csrf()).with(user("ana@teste.com"))
                        .param("texto", "  Ensaio amanhã às 19h  "))
                .andExpect(redirectedUrl("/chat/projetos/" + projeto.getId() + "#fim"));

        mvc.perform(get("/chat/projetos/" + projeto.getId()).with(user("bruno@teste.com")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Ensaio amanhã às 19h")))
                .andExpect(content().string(containsString("Ana Lima")));
        assertEquals("Ensaio amanhã às 19h", mensagens.findAll().get(0).getTexto());
    }

    @Test
    @WithMockUser("eva@teste.com")
    void quemNaoParticipaNaoLeNemEscreveNoProjeto() throws Exception {
        mvc.perform(get("/chat/projetos/" + projeto.getId())).andExpect(status().isNotFound());
        mvc.perform(post("/chat/projetos/" + projeto.getId()).with(csrf()).param("texto", "oi"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/chat/projetos/" + projeto.getId() + "/novas")).andExpect(status().isNotFound());
        assertEquals(0, mensagens.count());
    }

    @Test
    void conversaPessoalSoEntreAsDuasPessoas() throws Exception {
        mvc.perform(post("/chat/pessoas/" + bruno.getId()).with(csrf()).with(user("ana@teste.com"))
                .param("texto", "Bruno, pode revisar o orçamento?"));

        mvc.perform(get("/chat/pessoas/" + ana.getId()).with(user("bruno@teste.com")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Bruno, pode revisar o orçamento?")));
        // Eva não divide projeto com ninguém: nem abre, nem escreve
        mvc.perform(get("/chat/pessoas/" + ana.getId()).with(user("eva@teste.com"))).andExpect(status().isNotFound());
        mvc.perform(post("/chat/pessoas/" + ana.getId()).with(csrf()).with(user("eva@teste.com")).param("texto", "oi"))
                .andExpect(flash().attribute("erro", containsString("divide algum projeto")));
        assertEquals(1, mensagens.count());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void naoConversaConsigoMesmaNemComQuemNaoExiste() throws Exception {
        mvc.perform(get("/chat/pessoas/" + ana.getId())).andExpect(status().isNotFound());
        mvc.perform(get("/chat/pessoas/999999")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void mensagemVaziaOuGrandeDemaisERecusada() throws Exception {
        mvc.perform(post("/chat/projetos/" + projeto.getId()).with(csrf()).param("texto", "   "))
                .andExpect(flash().attribute("erro", "Escreva a mensagem antes de enviar."));
        mvc.perform(post("/chat/projetos/" + projeto.getId()).with(csrf()).header("X-SGC-Script", "1")
                        .param("texto", "x".repeat(Mensagem.TAMANHO_MAXIMO + 1)))
                .andExpect(status().isUnprocessableEntity());
        assertEquals(0, mensagens.count());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void envioPeloScriptNaoRedireciona() throws Exception {
        mvc.perform(post("/chat/projetos/" + projeto.getId()).with(csrf()).header("X-SGC-Script", "1")
                        .param("texto", "oi"))
                .andExpect(status().isNoContent());
    }

    @Test
    void naoLidasAparecemEZeramAoAbrir() throws Exception {
        mvc.perform(post("/chat/projetos/" + projeto.getId()).with(csrf()).with(user("ana@teste.com")).param("texto", "um"));
        mvc.perform(post("/chat/projetos/" + projeto.getId()).with(csrf()).with(user("ana@teste.com")).param("texto", "dois"));
        mvc.perform(post("/chat/pessoas/" + bruno.getId()).with(csrf()).with(user("ana@teste.com")).param("texto", "três"));

        assertEquals(3, chat.totalNaoLidas("bruno@teste.com"));
        assertEquals(0, chat.totalNaoLidas("ana@teste.com")); // as próprias não contam
        mvc.perform(get("/historico").with(user("bruno@teste.com")))
                .andExpect(content().string(containsString("3 mensagens não lidas")));

        mvc.perform(get("/chat/projetos/" + projeto.getId()).with(user("bruno@teste.com")));
        assertEquals(1, chat.totalNaoLidas("bruno@teste.com"));
        mvc.perform(get("/chat/pessoas/" + ana.getId()).with(user("bruno@teste.com")));
        assertEquals(0, chat.totalNaoLidas("bruno@teste.com"));
    }

    @Test
    void novasTrazSoODepoisDoUltimoVisto() throws Exception {
        mvc.perform(post("/chat/projetos/" + projeto.getId()).with(csrf()).with(user("ana@teste.com")).param("texto", "primeira"));
        Long primeira = mensagens.findAll().get(0).getId();
        mvc.perform(post("/chat/projetos/" + projeto.getId()).with(csrf()).with(user("ana@teste.com")).param("texto", "segunda"));

        mvc.perform(get("/chat/projetos/" + projeto.getId() + "/novas").param("depois", primeira.toString())
                        .with(user("bruno@teste.com")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("segunda")))
                .andExpect(content().string(not(containsString("primeira"))))
                .andExpect(content().string(not(containsString("<html"))));
    }

    @Test
    void textoComHtmlApareceEscapado() throws Exception {
        mvc.perform(post("/chat/projetos/" + projeto.getId()).with(csrf()).with(user("ana@teste.com"))
                .param("texto", "<script>alert(1)</script>"));
        mvc.perform(get("/chat/projetos/" + projeto.getId()).with(user("bruno@teste.com")))
                .andExpect(content().string(containsString("&lt;script&gt;alert(1)&lt;/script&gt;")));
    }

    @Test
    void quemSaiDoProjetoLeAConversaAntigaMasNaoEscreve() throws Exception {
        mvc.perform(post("/chat/pessoas/" + bruno.getId()).with(csrf()).with(user("ana@teste.com")).param("texto", "valeu!"));
        Projeto p = projetos.findById(projeto.getId()).orElseThrow();
        p.getParticipacoes().stream().filter(pa -> pa.getUsuario().getId().equals(bruno.getId())).toList()
                .forEach(pa -> p.removerParticipacao(pa.getId()));
        projetos.saveAndFlush(p);

        mvc.perform(get("/chat/pessoas/" + ana.getId()).with(user("bruno@teste.com")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("valeu!")))
                .andExpect(content().string(containsString("só para leitura")))
                .andExpect(content().string(not(containsString("data-chat-envio"))));
    }

    @Test
    void visitanteSemLoginVaiParaOLogin() throws Exception {
        mvc.perform(get("/chat")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }
}

package br.edu.aesa.sgc.usuario;

import jakarta.servlet.http.Cookie;
import org.springframework.mock.web.MockHttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** "Manter-me conectado" na tela de login. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ManterConectadoTest {

    private static final String COOKIE = "sgc-lembrar";

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired LoginLembradoRepository lembrados;
    @Autowired ContaService conta;
    @Autowired PasswordEncoder encoder;

    @BeforeEach
    void criarConta() {
        usuarios.save(new Usuario("Ana", "ana@teste.com", encoder.encode("senha123")));
    }

    private Cookie entrarLembrando() throws Exception {
        Cookie c = mvc.perform(post("/login").with(csrf())
                        .param("username", "ana@teste.com").param("password", "senha123").param("lembrar", "true"))
                .andExpect(redirectedUrl("/"))
                .andReturn().getResponse().getCookie(COOKIE);
        assertNotNull(c, "marcando a caixa, o navegador recebe o cookie");
        return c;
    }

    @Test
    void telaDeLoginTemACaixa() throws Exception {
        mvc.perform(get("/login")).andExpect(content().string(containsString("Manter-me conectado")));
    }

    @Test
    void marcandoACaixaOCookieValeTrintaDiasESoParaOServidor() throws Exception {
        Cookie c = entrarLembrando();

        assertEquals(30 * 24 * 3600, c.getMaxAge());
        assertTrue(c.isHttpOnly(), "JavaScript da página não lê o cookie");
        assertFalse(c.getValue().contains("ana"), "o cookie não leva o e-mail");
        assertEquals(1, lembrados.countByEmail("ana@teste.com"));
    }

    @Test
    void semMarcarNaoGuardaNada() throws Exception {
        var resposta = mvc.perform(post("/login").with(csrf())
                        .param("username", "ana@teste.com").param("password", "senha123"))
                .andExpect(redirectedUrl("/"))
                .andReturn().getResponse();

        assertNull(resposta.getCookie(COOKIE));
        assertEquals(0, lembrados.countByEmail("ana@teste.com"));
    }

    @Test
    void comOCookieEntraMesmoSemSessaoEOTokenMuda() throws Exception {
        Cookie c = entrarLembrando();
        String tokenAntes = lembrados.findAll().getFirst().getToken();

        // navegador fechado e aberto de novo: sem sessão, só com o cookie
        Cookie novo = mvc.perform(get("/").cookie(c))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie(COOKIE);

        assertNotNull(novo, "a cada uso o cookie é renovado");
        assertNotEquals(tokenAntes, lembrados.findAll().getFirst().getToken());
    }

    @Test
    void semCookieNemSessaoPedeLogin() throws Exception {
        mvc.perform(get("/projetos")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void sairDoSistemaApagaOLoginLembrado() throws Exception {
        Cookie antigo = entrarLembrando();
        // quem clica em "Sair" está com a página aberta: o cookie abriu uma sessão e foi trocado por um novo
        var visita = mvc.perform(get("/").cookie(antigo)).andExpect(status().isOk()).andReturn();
        MockHttpSession sessao = (MockHttpSession) visita.getRequest().getSession();
        Cookie c = visita.getResponse().getCookie(COOKIE);

        mvc.perform(post("/logout").with(csrf()).session(sessao).cookie(c))
                .andExpect(redirectedUrl("/login?logout"))
                .andExpect(cookie().maxAge(COOKIE, 0));

        assertEquals(0, lembrados.countByEmail("ana@teste.com"));
        mvc.perform(get("/projetos").cookie(c)).andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void trocarASenhaDesconectaOsNavegadoresLembrados() throws Exception {
        Cookie c = entrarLembrando();

        conta.alterarSenha("ana@teste.com", "senha123", "novaSenha1", "novaSenha1");

        assertEquals(0, lembrados.countByEmail("ana@teste.com"));
        mvc.perform(get("/projetos").cookie(c)).andExpect(redirectedUrlPattern("**/login"));
    }
}

package br.edu.aesa.sgc.usuario;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Cadastro confirmado por link enviado ao e-mail. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ConfirmacaoEmailTest {

    private static final Pattern LINK = Pattern.compile("(https?://\\S+/cadastro/confirmar\\?token=)([A-Za-z0-9_-]+)");

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired TokenConfirmacaoRepository tokens;
    @Autowired PasswordEncoder encoder;
    @MockBean Correio correio;

    private void cadastrar(String email) throws Exception {
        mvc.perform(post("/cadastro").with(csrf())
                        .param("nome", "Bia").param("email", email).param("senha", "segredo123"))
                .andExpect(redirectedUrl("/cadastro/confirme"))
                .andExpect(flash().attribute("emailEnviado", email.toLowerCase()));
    }

    /** O token que foi no último e-mail enviado para este endereço. */
    private String tokenEnviadoPara(String email) {
        ArgumentCaptor<String> texto = ArgumentCaptor.forClass(String.class);
        verify(correio, atLeastOnce()).enviar(eq(email), anyString(), texto.capture());
        Matcher m = LINK.matcher(texto.getValue());
        assertTrue(m.find(), "o e-mail deveria trazer o link de confirmação");
        return m.group(2);
    }

    @Test
    void cadastroNovoFicaPendenteEEnviaLinkPorEmail() throws Exception {
        cadastrar("bia@teste.com");

        assertFalse(usuarios.findByEmail("bia@teste.com").orElseThrow().isEmailConfirmado());
        String token = tokenEnviadoPara("bia@teste.com");
        // o banco guarda só o hash, nunca o token que foi no e-mail
        var salvo = tokens.findAll().getFirst();
        assertNotEquals(token, salvo.getTokenHash());
        assertEquals(ConfirmacaoEmailService.hash(token), salvo.getTokenHash());
    }

    @Test
    void semConfirmarNaoEntraEComSenhaErradaNaoRevelaNada() throws Exception {
        cadastrar("bia@teste.com");

        mvc.perform(post("/login").with(csrf()).param("username", "bia@teste.com").param("password", "segredo123"))
                .andExpect(redirectedUrl("/login?pendente"));
        // senha errada: mesma resposta de qualquer erro, sem contar que a conta existe e está pendente
        mvc.perform(post("/login").with(csrf()).param("username", "bia@teste.com").param("password", "errada"))
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void linkConfirmaAContaELiberaOLogin() throws Exception {
        cadastrar("bia@teste.com");
        String token = tokenEnviadoPara("bia@teste.com");

        mvc.perform(get("/cadastro/confirmar").param("token", token))
                .andExpect(redirectedUrl("/login?confirmado"));

        assertTrue(usuarios.findByEmail("bia@teste.com").orElseThrow().isEmailConfirmado());
        assertTrue(tokens.findAll().isEmpty(), "o link só vale uma vez");
        mvc.perform(post("/login").with(csrf()).param("username", "bia@teste.com").param("password", "segredo123"))
                .andExpect(redirectedUrl("/"));
        // usar o mesmo link de novo não funciona
        mvc.perform(get("/cadastro/confirmar").param("token", token))
                .andExpect(status().isOk()).andExpect(model().attribute("estado", "invalido"));
    }

    @Test
    void linkErradoOuVazioEhRecusado() throws Exception {
        mvc.perform(get("/cadastro/confirmar").param("token", "nao-existe"))
                .andExpect(status().isOk()).andExpect(model().attribute("estado", "invalido"));
        mvc.perform(get("/cadastro/confirmar"))
                .andExpect(status().isOk()).andExpect(model().attribute("estado", "invalido"));
    }

    @Test
    void linkVencidoNaoConfirma() throws Exception {
        Usuario u = new Usuario("Caio", "caio@teste.com", encoder.encode("segredo123"));
        u.aguardarConfirmacaoDeEmail();
        usuarios.save(u);
        Instant ontem = Instant.now().minusSeconds(2 * 24 * 3600);
        tokens.save(new TokenConfirmacao(u, ConfirmacaoEmailService.hash("token-velho"), ontem, ontem.plusSeconds(24 * 3600)));

        mvc.perform(get("/cadastro/confirmar").param("token", "token-velho"))
                .andExpect(status().isOk()).andExpect(model().attribute("estado", "expirado"));
        assertFalse(usuarios.findByEmail("caio@teste.com").orElseThrow().isEmailConfirmado());
    }

    @Test
    void reenvioTrocaOLinkEOAntigoParaDeValer() throws Exception {
        Usuario u = new Usuario("Caio", "caio@teste.com", encoder.encode("segredo123"));
        u.aguardarConfirmacaoDeEmail();
        usuarios.save(u);
        Instant faz5min = Instant.now().minusSeconds(300);
        tokens.save(new TokenConfirmacao(u, ConfirmacaoEmailService.hash("token-antigo"), faz5min, faz5min.plusSeconds(24 * 3600)));

        mvc.perform(post("/cadastro/reenviar").with(csrf()).param("email", "CAIO@teste.com"))
                .andExpect(redirectedUrl("/cadastro/confirme"));

        String novo = tokenEnviadoPara("caio@teste.com");
        mvc.perform(get("/cadastro/confirmar").param("token", "token-antigo"))
                .andExpect(model().attribute("estado", "invalido"));
        mvc.perform(get("/cadastro/confirmar").param("token", novo))
                .andExpect(redirectedUrl("/login?confirmado"));
    }

    @Test
    void reenvioNaoEntregaNadaParaContaInexistenteOuJaConfirmada() throws Exception {
        usuarios.save(new Usuario("Duda", "duda@teste.com", encoder.encode("segredo123")));   // já confirmada

        mvc.perform(post("/cadastro/reenviar").with(csrf()).param("email", "ninguem@teste.com"))
                .andExpect(redirectedUrl("/cadastro/confirme"));
        mvc.perform(post("/cadastro/reenviar").with(csrf()).param("email", "duda@teste.com"))
                .andExpect(redirectedUrl("/cadastro/confirme"));

        verify(correio, never()).enviar(anyString(), anyString(), anyString());
    }

    @Test
    void reenvioSeguidoEsperaUmMinuto() throws Exception {
        cadastrar("bia@teste.com");
        mvc.perform(post("/cadastro/reenviar").with(csrf()).param("email", "bia@teste.com"));

        // só o e-mail do cadastro: o reenvio imediato foi ignorado
        verify(correio, times(1)).enviar(eq("bia@teste.com"), anyString(), anyString());
    }

    @Test
    void falhaNoEnvioNaoImpedeOCadastro() throws Exception {
        doThrow(new RuntimeException("SMTP fora do ar")).when(correio).enviar(anyString(), anyString(), anyString());

        cadastrar("bia@teste.com");

        assertTrue(usuarios.findByEmail("bia@teste.com").isPresent());
    }

    @Test
    void cadastroRepetidoDeContaPendenteOfereceReenviarOLink() throws Exception {
        cadastrar("bia@teste.com");

        mvc.perform(post("/cadastro").with(csrf())
                        .param("nome", "Bia").param("email", "BIA@teste.com").param("senha", "outra123"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("cadastroForm", "email"))
                .andExpect(model().attribute("reenviarPara", "bia@teste.com"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Reenviar link")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("ainda não foi confirmado")));
    }

    @Test
    void cadastroRepetidoDeContaConfirmadaNaoOfereceReenvio() throws Exception {
        usuarios.save(new Usuario("Duda", "duda@teste.com", encoder.encode("segredo123")));

        mvc.perform(post("/cadastro").with(csrf())
                        .param("nome", "Duda").param("email", "duda@teste.com").param("senha", "outra123"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("cadastroForm", "email"))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Reenviar link"))));
    }

    @Test
    void paginasDeConfirmacaoSaoPublicas() throws Exception {
        mvc.perform(get("/cadastro/confirme")).andExpect(status().isOk());
    }
}

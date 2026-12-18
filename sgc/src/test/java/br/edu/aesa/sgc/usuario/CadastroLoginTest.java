package br.edu.aesa.sgc.usuario;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** RF-01: cadastro e login de usuários. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CadastroLoginTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired PasswordEncoder encoder;

    @Test
    void paginasDeLoginECadastroSaoPublicas() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk());
        mvc.perform(get("/cadastro")).andExpect(status().isOk());
    }

    @Test
    void paginaInicialMostraApresentacaoParaQuemNaoEntrou() throws Exception {
        mvc.perform(get("/")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/inicio"));
    }

    @Test
    void cadastroValidoCriaUsuarioComSenhaCriptografada() throws Exception {
        mvc.perform(post("/cadastro").with(csrf())
                        .param("nome", "Maria").param("email", "Maria@Teste.com").param("senha", "segredo123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cadastro/confirme"));

        var salvo = usuarios.findByEmail("maria@teste.com").orElseThrow();
        assertNotEquals("segredo123", salvo.getSenhaHash());
        assertTrue(encoder.matches("segredo123", salvo.getSenhaHash()));
    }

    @Test
    void cadastroComEmailRepetidoEhRecusado() throws Exception {
        usuarios.save(new Usuario("João", "joao@teste.com", encoder.encode("abcdef")));

        mvc.perform(post("/cadastro").with(csrf())
                        .param("nome", "Outro João").param("email", "JOAO@teste.com").param("senha", "123456"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("cadastroForm", "email"));
    }

    @Test
    void cadastroComDadosInvalidosEhRecusado() throws Exception {
        mvc.perform(post("/cadastro").with(csrf())
                        .param("nome", "").param("email", "nao-e-email").param("senha", "123"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("cadastroForm", "nome", "email", "senha"));
    }

    @Test
    void loginComSenhaCertaEntraEComSenhaErradaNao() throws Exception {
        usuarios.save(new Usuario("Ana", "ana@teste.com", encoder.encode("senha123")));

        mvc.perform(post("/login").with(csrf()).param("username", "ana@teste.com").param("password", "senha123"))
                .andExpect(redirectedUrl("/"));
        mvc.perform(post("/login").with(csrf()).param("username", "ana@teste.com").param("password", "errada"))
                .andExpect(redirectedUrl("/login?error"));
    }
}

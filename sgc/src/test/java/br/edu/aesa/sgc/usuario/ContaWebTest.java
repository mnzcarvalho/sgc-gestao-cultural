package br.edu.aesa.sgc.usuario;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Minha conta: trocar nome e senha. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ContaWebTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired PasswordEncoder encoder;

    @BeforeEach
    void preparar() {
        usuarios.save(new Usuario("Ana", "ana@teste.com", encoder.encode("senha-antiga")));
    }

    private Usuario ana() {
        return usuarios.findByEmail("ana@teste.com").orElseThrow();
    }

    @Test
    @WithMockUser("ana@teste.com")
    void paginaMostraOEmail() throws Exception {
        mvc.perform(get("/conta")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void alteraONome() throws Exception {
        mvc.perform(post("/conta/nome").with(csrf()).param("nome", "  Ana Maria "))
                .andExpect(flash().attributeExists("msg"));
        assertEquals("Ana Maria", ana().getNome());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void nomeEmBrancoEhRecusado() throws Exception {
        mvc.perform(post("/conta/nome").with(csrf()).param("nome", " "))
                .andExpect(flash().attributeExists("erro"));
        assertEquals("Ana", ana().getNome());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void trocaASenhaQuandoTudoEstaCerto() throws Exception {
        mvc.perform(post("/conta/senha").with(csrf())
                        .param("senhaAtual", "senha-antiga").param("novaSenha", "senha-nova").param("confirmacao", "senha-nova"))
                .andExpect(flash().attributeExists("msg"));
        assertTrue(encoder.matches("senha-nova", ana().getSenhaHash()));
        assertFalse(encoder.matches("senha-antiga", ana().getSenhaHash()));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void recusaSenhaAtualErradaConfirmacaoDiferenteESenhaCurta() throws Exception {
        mvc.perform(post("/conta/senha").with(csrf())
                        .param("senhaAtual", "errada").param("novaSenha", "senha-nova").param("confirmacao", "senha-nova"))
                .andExpect(flash().attributeExists("erro"));
        mvc.perform(post("/conta/senha").with(csrf())
                        .param("senhaAtual", "senha-antiga").param("novaSenha", "senha-nova").param("confirmacao", "outra"))
                .andExpect(flash().attributeExists("erro"));
        mvc.perform(post("/conta/senha").with(csrf())
                        .param("senhaAtual", "senha-antiga").param("novaSenha", "123").param("confirmacao", "123"))
                .andExpect(flash().attributeExists("erro"));
        assertTrue(encoder.matches("senha-antiga", ana().getSenhaHash()));
    }

    @Test
    void contaExigeLogin() throws Exception {
        mvc.perform(get("/conta")).andExpect(status().is3xxRedirection());
        mvc.perform(post("/conta/nome").with(csrf()).param("nome", "X")).andExpect(status().is3xxRedirection());
    }
}

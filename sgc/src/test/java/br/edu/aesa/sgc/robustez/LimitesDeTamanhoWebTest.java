package br.edu.aesa.sgc.robustez;

import br.edu.aesa.sgc.edital.Edital;
import br.edu.aesa.sgc.edital.EditalRepository;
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

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Valores no limite de cada campo são gravados sem erro; um caractere a mais é recusado com mensagem no campo. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LimitesDeTamanhoWebTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired EditalRepository editais;
    @Autowired Clock relogio;

    Usuario ana;
    Projeto projeto;
    String prazo;

    @BeforeEach
    void preparar() {
        prazo = LocalDate.now(relogio).plusDays(10).toString();
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
        projeto = new Projeto("Festival", null, null);
        projeto.adicionarPessoa(ana, Papel.CRIADOR);
        projeto = projetos.saveAndFlush(projeto);
    }

    private static String x(int n) {
        return "x".repeat(n);
    }

    private String urlEditais() {
        return "/projetos/" + projeto.getId() + "/editais";
    }

    private int totalEditais() {
        return editais.findByProjetoIdOrderByPrazoInscricaoAsc(projeto.getId()).size();
    }

    // ---------- projeto ----------

    @Test
    @WithMockUser("ana@teste.com")
    void descricaoDe2000CaracteresEhGravadaEDe2001EhRecusada() throws Exception {
        mvc.perform(post("/projetos").with(csrf()).param("nome", "Longo").param("descricao", x(2000)))
                .andExpect(status().is3xxRedirection());
        projetos.flush();
        var gravado = projetos.findDoUsuario(ana.getId()).stream().filter(p -> p.getNome().equals("Longo")).findFirst().orElseThrow();
        assertEquals(2000, gravado.getDescricao().length());

        mvc.perform(post("/projetos").with(csrf()).param("nome", "Longo demais").param("descricao", x(2001)))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("projetoForm", "descricao"));
        assertEquals(2, projetos.findDoUsuario(ana.getId()).size());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void nomeDeProjetoCom120EhGravadoECom121EhRecusado() throws Exception {
        mvc.perform(post("/projetos").with(csrf()).param("nome", x(120)))
                .andExpect(status().is3xxRedirection());
        projetos.flush();
        assertTrue(projetos.findDoUsuario(ana.getId()).stream().anyMatch(p -> p.getNome().length() == 120));

        mvc.perform(post("/projetos").with(csrf()).param("nome", x(121)))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("projetoForm", "nome"));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void editarProjetoNoLimiteDeTamanhoFunciona() throws Exception {
        mvc.perform(post("/projetos/" + projeto.getId()).with(csrf()).param("nome", x(120)).param("descricao", x(2000)))
                .andExpect(redirectedUrl("/projetos/" + projeto.getId()));
        projetos.flush();
        mvc.perform(post("/projetos/" + projeto.getId()).with(csrf()).param("nome", x(121)))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("projetoForm", "nome"));
    }

    // ---------- edital ----------

    @Test
    @WithMockUser("ana@teste.com")
    void nomeEOrgaoDeEditalCom160SaoGravadosECom161SaoRecusados() throws Exception {
        mvc.perform(post(urlEditais()).with(csrf()).param("nome", x(160)).param("orgao", x(160)).param("prazoInscricao", prazo))
                .andExpect(status().is3xxRedirection());
        editais.flush();
        assertEquals(1, totalEditais());

        mvc.perform(post(urlEditais()).with(csrf()).param("nome", x(161)).param("orgao", x(161)).param("prazoInscricao", prazo))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("editalForm", "nome", "orgao"));
        assertEquals(1, totalEditais());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void linkDe500CaracteresEhGravadoEDe501EhRecusado() throws Exception {
        String link500 = "https://" + x(492);
        mvc.perform(post(urlEditais()).with(csrf()).param("nome", "E").param("link", link500).param("prazoInscricao", prazo))
                .andExpect(status().is3xxRedirection());
        editais.flush();
        assertEquals(link500, editais.findByProjetoIdOrderByPrazoInscricaoAsc(projeto.getId()).get(0).getLink());

        mvc.perform(post(urlEditais()).with(csrf()).param("nome", "E2").param("link", link500 + "x").param("prazoInscricao", prazo))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("editalForm", "link"));
        assertEquals(1, totalEditais());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void linhaDeDocumentoExigidoCom160EhGravadaECom161EhRecusada() throws Exception {
        mvc.perform(post(urlEditais()).with(csrf()).param("nome", "E").param("prazoInscricao", prazo)
                        .param("documentosExigidos", "RG\n" + x(160)))
                .andExpect(status().is3xxRedirection());
        editais.flush();
        Edital e = editais.findByProjetoIdOrderByPrazoInscricaoAsc(projeto.getId()).get(0);
        assertEquals(List.of("RG", x(160)), e.getDocumentosExigidos());

        mvc.perform(post(urlEditais()).with(csrf()).param("nome", "E2").param("prazoInscricao", prazo)
                        .param("documentosExigidos", "RG\n" + x(161)))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("editalForm", "linhasValidas"));
        assertEquals(1, totalEditais());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void linhaDe160CaracteresComEspacosNasPontasEhAceitaPoisOEspacoEhRemovido() throws Exception {
        mvc.perform(post(urlEditais()).with(csrf()).param("nome", "E").param("prazoInscricao", prazo)
                        .param("documentosExigidos", "  " + x(160) + "  "))
                .andExpect(status().is3xxRedirection());
        editais.flush();
        assertEquals(List.of(x(160)), editais.findByProjetoIdOrderByPrazoInscricaoAsc(projeto.getId()).get(0).getDocumentosExigidos());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void linkComJavascriptEhRecusadoMasHttpPassa() throws Exception {
        mvc.perform(post(urlEditais()).with(csrf()).param("nome", "E").param("prazoInscricao", prazo)
                        .param("link", "javascript:alert(1)"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("editalForm", "link"));
        mvc.perform(post(urlEditais()).with(csrf()).param("nome", "E").param("prazoInscricao", prazo)
                        .param("link", "data:text/html,<script>alert(1)</script>"))
                .andExpect(model().attributeHasFieldErrors("editalForm", "link"));
        mvc.perform(post(urlEditais()).with(csrf()).param("nome", "E").param("prazoInscricao", prazo)
                        .param("link", "http://exemplo.gov.br"))
                .andExpect(status().is3xxRedirection());
        assertEquals(1, totalEditais());
    }

    // ---------- cadastro ----------

    private static String emailCom(int tamanho) {
        int corpoDoDominio = tamanho - 60 - 1 - 4;   // 60 do usuário, '@' e ".com"
        return "u".repeat(60) + "@" + "d".repeat(50) + "." + "d".repeat(corpoDoDominio - 51) + ".com";
    }

    @Test
    void cadastroNoLimiteDeTamanhoEhGravadoSemErro() throws Exception {
        String email = emailCom(160);
        assertEquals(160, email.length());
        mvc.perform(post("/cadastro").with(csrf()).param("nome", x(120)).param("email", email).param("senha", x(72)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cadastro/confirme"));
        usuarios.flush();
        var salvo = usuarios.findByEmail(email).orElseThrow();
        assertEquals(120, salvo.getNome().length());
    }

    @Test
    void nomeDe121EmailDe161ESenhaDe73SaoRecusados() throws Exception {
        mvc.perform(post("/cadastro").with(csrf()).param("nome", x(121)).param("email", "a@teste.com").param("senha", "123456"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("cadastroForm", "nome"));
        mvc.perform(post("/cadastro").with(csrf()).param("nome", "Ok").param("email", emailCom(161)).param("senha", "123456"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("cadastroForm", "email"));
        mvc.perform(post("/cadastro").with(csrf()).param("nome", "Ok").param("email", "b@teste.com").param("senha", x(73)))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("cadastroForm", "senha"));
        assertTrue(usuarios.findByEmail("a@teste.com").isEmpty());
        assertTrue(usuarios.findByEmail("b@teste.com").isEmpty());
    }

    @Test
    void senhaDe5CaracteresEhRecusada() throws Exception {
        mvc.perform(post("/cadastro").with(csrf()).param("nome", "Ok").param("email", "c@teste.com").param("senha", "12345"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("cadastroForm", "senha"));
    }
}

package br.edu.aesa.sgc.edital;

import br.edu.aesa.sgc.documento.Documento;
import br.edu.aesa.sgc.documento.DocumentoRepository;
import br.edu.aesa.sgc.projeto.Papel;
import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.projeto.ProjetoRepository;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Editais: cadastro manual, permissões e conferência de documentos. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class EditalWebTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired EditalRepository editais;
    @Autowired DocumentoRepository documentos;
    @Autowired br.edu.aesa.sgc.catalogo.OpcaoRepository opcoes;

    Usuario ana, bruno, carla, eva;
    Projeto projeto;

    @BeforeEach
    void preparar() {
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
        bruno = usuarios.save(new Usuario("Bruno", "bruno@teste.com", "hash"));
        carla = usuarios.save(new Usuario("Carla", "carla@teste.com", "hash"));
        eva = usuarios.save(new Usuario("Eva", "eva@teste.com", "hash"));
        projeto = new Projeto("Festival", null, null);
        projeto.adicionarPessoa(ana, Papel.CRIADOR);
        projeto.adicionarPessoa(bruno, Papel.GERENTE);
        projeto.adicionarPessoa(carla, Papel.COLABORADOR);
        projeto = projetos.saveAndFlush(projeto);
    }

    private Edital novoEdital() {
        return editais.saveAndFlush(new Edital(projeto, "Edital Cultura PE", "Funcultura", LocalDate.of(2027, 3, 1),
                "https://exemplo.gov.br/edital", List.of("RG", "Currículo", "Comprovante")));
    }

    private String urlProjeto(String sufixo) {
        return "/projetos/" + projeto.getId() + sufixo;
    }

    // ---------- cadastro ----------

    @Test
    @WithMockUser("ana@teste.com")
    void criadorCadastraEditalComListaDeDocumentos() throws Exception {
        mvc.perform(post(urlProjeto("/editais")).with(csrf())
                        .param("nome", " Edital Cultura PE ").param("orgao", "Funcultura")
                        .param("prazoInscricao", "2027-03-01").param("link", "https://exemplo.gov.br")
                        .param("documentosExigidos", "RG\n\n  Currículo \nRG\r\nComprovante"))
                .andExpect(status().is3xxRedirection());

        var lista = editais.findByProjetoIdOrderByPrazoInscricaoAsc(projeto.getId());
        assertEquals(1, lista.size());
        assertEquals("Edital Cultura PE", lista.get(0).getNome());
        assertEquals(List.of("RG", "Currículo", "Comprovante"), lista.get(0).getDocumentosExigidos());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void gerenteNaoMexeEmEditaisSoOCriador() throws Exception {
        mvc.perform(post(urlProjeto("/editais")).with(csrf())
                        .param("nome", "Outro").param("prazoInscricao", "2027-05-05"))
                .andExpect(status().isForbidden());
        assertTrue(editais.findByProjetoIdOrderByPrazoInscricaoAsc(projeto.getId()).isEmpty());

        Edital e = novoEdital();
        mvc.perform(post("/editais/" + e.getId() + "/excluir").with(csrf())).andExpect(status().isForbidden());
        // mas vê a conferência dos documentos, que é a parte dele
        mvc.perform(get(e.getEndereco())).andExpect(status().isOk())
                .andExpect(content().string(Matchers.not(Matchers.containsString(e.getEndereco() + "/editar"))));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void cadastroSemNomeOuSemPrazoOuComLinkPerigosoEhRecusado() throws Exception {
        mvc.perform(post(urlProjeto("/editais")).with(csrf())
                        .param("nome", "").param("link", "javascript:alert(1)"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("editalForm", "nome", "prazoInscricao", "link"));
        assertTrue(editais.findByProjetoIdOrderByPrazoInscricaoAsc(projeto.getId()).isEmpty());
    }

    @Test
    @WithMockUser("carla@teste.com")
    void colaboradorNaoCadastraEditalMasVeAListaEODetalheSemConferencia() throws Exception {
        mvc.perform(post(urlProjeto("/editais")).with(csrf())
                        .param("nome", "X").param("prazoInscricao", "2027-05-05"))
                .andExpect(status().isForbidden());
        mvc.perform(get(urlProjeto("/editais/novo"))).andExpect(status().isForbidden());

        Edital e = novoEdital();
        mvc.perform(get(urlProjeto("/editais"))).andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Edital Cultura PE")))
                .andExpect(content().string(Matchers.not(Matchers.containsString("Novo edital"))));
        mvc.perform(get(e.getEndereco())).andExpect(status().isOk())
                .andExpect(content().string(Matchers.not(Matchers.containsString("Enviado por"))));
        mvc.perform(post("/editais/" + e.getId()).with(csrf()).param("nome", "Mudou").param("prazoInscricao", "2027-05-05"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/editais/" + e.getId() + "/excluir").with(csrf())).andExpect(status().isForbidden());
        assertEquals("Edital Cultura PE", editais.findById(e.getId()).orElseThrow().getNome());
    }

    @Test
    @WithMockUser("eva@teste.com")
    void quemNaoEhDoProjetoNaoVeEditais() throws Exception {
        Edital e = novoEdital();
        mvc.perform(get(urlProjeto("/editais"))).andExpect(status().isNotFound());
        mvc.perform(get("/editais/" + e.getId())).andExpect(status().isNotFound());
        mvc.perform(get("/editais/" + e.getId() + "/editar")).andExpect(status().isNotFound());
        mvc.perform(post("/editais/" + e.getId() + "/excluir").with(csrf())).andExpect(status().isNotFound());
        assertTrue(editais.findById(e.getId()).isPresent());
    }

    // ---------- editar e excluir ----------

    @Test
    @WithMockUser("ana@teste.com")
    void criadorEditaEExcluiEdital() throws Exception {
        Edital e = novoEdital();

        mvc.perform(post("/editais/" + e.getId()).with(csrf())
                        .param("nome", "Novo nome").param("prazoInscricao", "2027-04-10").param("documentosExigidos", "Só RG"))
                .andExpect(redirectedUrl(e.getEndereco()));
        Edital editado = editais.carregar(e.getId()).orElseThrow();
        assertEquals("Novo nome", editado.getNome());
        assertEquals(List.of("Só RG"), editado.getDocumentosExigidos());

        mvc.perform(post("/editais/" + e.getId() + "/excluir").with(csrf())).andExpect(flash().attributeExists("msg"));
        assertTrue(editais.findById(e.getId()).isEmpty());
    }

    // ---------- conferência ----------

    @Test
    @WithMockUser("bruno@teste.com")
    void gerenteVeAConferenciaDosDocumentosExigidos() throws Exception {
        Edital e = novoEdital();
        var daCarla = br.edu.aesa.sgc.TestesApoio.integrante(projeto, carla);
        documentos.saveAndFlush(new Documento(projeto, daCarla, br.edu.aesa.sgc.TestesApoio.categoria(opcoes, "RG"),
                "rg.pdf", "a1", "application/pdf", 1, null, LocalDateTime.now()));
        documentos.saveAndFlush(new Documento(projeto, daCarla, br.edu.aesa.sgc.TestesApoio.categoria(opcoes, "Currículo"),
                "cv.pdf", "a2", "application/pdf", 1, LocalDate.of(2027, 1, 1), LocalDateTime.now()));   // vence antes do prazo (01/03/2027)

        mvc.perform(get(e.getEndereco()))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.allOf(
                        Matchers.containsString("Enviado"),
                        Matchers.containsString("Vence antes do prazo"),
                        Matchers.containsString("Faltando"),
                        Matchers.containsString("Carla"))));
    }
}

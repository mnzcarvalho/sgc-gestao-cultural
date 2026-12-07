package br.edu.aesa.sgc.robustez;

import br.edu.aesa.sgc.TestesApoio;
import br.edu.aesa.sgc.catalogo.OpcaoRepository;
import br.edu.aesa.sgc.documento.ArmazenamentoDeArquivos;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** CSRF, páginas protegidas, login tolerante, pedidos malformados e download com tipo de arquivo estranho. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SegurancaWebTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired DocumentoRepository documentos;
    @Autowired OpcaoRepository opcoes;
    @Autowired ArmazenamentoDeArquivos armazenamento;
    @Autowired PasswordEncoder encoder;

    Usuario ana;
    Projeto projeto;

    @BeforeEach
    void preparar() {
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", encoder.encode("senha123")));
        projeto = new Projeto("Festival", null, null);
        projeto.adicionarPessoa(ana, Papel.CRIADOR);
        projeto = projetos.saveAndFlush(projeto);
    }

    private Documento documento(String contentType) {
        var arquivo = new MockMultipartFile("arquivo", "rg.pdf", "application/pdf", "conteudo".getBytes());
        String guardado = armazenamento.guardar(arquivo);
        return documentos.saveAndFlush(new Documento(projeto, TestesApoio.integrante(projeto, ana),
                TestesApoio.categoria(opcoes, "RG"), "rg.pdf", guardado, contentType, 8, null, LocalDateTime.now()));
    }

    // ---------- CSRF ----------

    @Test
    @WithMockUser("ana@teste.com")
    void postDeProjetoSemTokenCsrfEhBarradoENadaEhCriado() throws Exception {
        mvc.perform(post("/projetos").param("nome", "Sem token")).andExpect(status().isForbidden());
        mvc.perform(post("/projetos/" + projeto.getId()).param("nome", "Sem token")).andExpect(status().isForbidden());
        assertEquals(1, projetos.findDoUsuario(ana.getId()).size());
        assertEquals("Festival", projetos.findById(projeto.getId()).orElseThrow().getNome());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void exclusaoDeDocumentoSemTokenCsrfEhBarradaEODocumentoFicaIntacto() throws Exception {
        Documento doc = documento("application/pdf");

        mvc.perform(post("/documentos/" + doc.getId() + "/excluir")).andExpect(status().isForbidden());

        assertTrue(documentos.findById(doc.getId()).isPresent());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void trocaDeSenhaSemTokenCsrfEhBarradaEASenhaNaoMuda() throws Exception {
        String hashAntes = usuarios.findById(ana.getId()).orElseThrow().getSenhaHash();

        mvc.perform(post("/conta/senha")
                        .param("senhaAtual", "senha123").param("novaSenha", "hackeada1").param("confirmacao", "hackeada1"))
                .andExpect(status().isForbidden());

        assertEquals(hashAntes, usuarios.findById(ana.getId()).orElseThrow().getSenhaHash());
        assertTrue(encoder.matches("senha123", usuarios.findById(ana.getId()).orElseThrow().getSenhaHash()));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void criacaoNoCatalogoSemTokenCsrfEhBarradaENadaEhCriado() throws Exception {
        long antes = opcoes.count();

        mvc.perform(post("/catalogo").param("tipo", "FUNCAO").param("nome", "Invasora"))
                .andExpect(status().isForbidden());

        assertEquals(antes, opcoes.count());
    }

    @Test
    void postAnonimoSemTokenCsrfEhBarradoMesmoNoCadastro() throws Exception {
        mvc.perform(post("/cadastro").param("nome", "Eva").param("email", "eva@teste.com").param("senha", "123456"))
                .andExpect(status().isForbidden());
        assertTrue(usuarios.findByEmail("eva@teste.com").isEmpty());
    }

    // ---------- páginas protegidas ----------

    @Test
    void paginasProtegidasRedirecionamOAnonimoParaOLogin() throws Exception {
        for (String url : new String[]{"/projetos", "/projetos/novo", "/projetos/" + projeto.getId(),
                "/historico", "/conta", "/pessoas", "/projetos/" + projeto.getId() + "/documentos",
                "/projetos/" + projeto.getId() + "/editais", "/documentos/1/arquivo"}) {
            mvc.perform(get(url))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrlPattern("**/login"));
        }
    }

    @Test
    void enderecoDoSiteLevaOVisitanteAnonimoParaAApresentacao() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/inicio"));
    }

    @Test
    void paginasPublicasAbremSemLogin() throws Exception {
        mvc.perform(get("/inicio")).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Representações culturais")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Patrimônio histórico")));
        mvc.perform(get("/sobre")).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Sobre o projeto")));
    }

    @Test
    void postProtegidoDeAnonimoComTokenRedirecionaParaOLogin() throws Exception {
        mvc.perform(post("/projetos").with(csrf()).param("nome", "Anonimo"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    // ---------- login ----------

    @Test
    void loginComEmailEmMaiusculasEComEspacosFuncionaComASenhaCerta() throws Exception {
        mvc.perform(post("/login").with(csrf()).param("username", "  ANA@Teste.com ").param("password", "senha123"))
                .andExpect(redirectedUrl("/"));
    }

    @Test
    void loginComEmailMaiusculoMasSenhaErradaFalha() throws Exception {
        mvc.perform(post("/login").with(csrf()).param("username", "  ANA@Teste.com ").param("password", "errada"))
                .andExpect(redirectedUrl("/login?error"));
        mvc.perform(post("/login").with(csrf()).param("username", "ninguem@teste.com").param("password", "senha123"))
                .andExpect(redirectedUrl("/login?error"));
    }

    // ---------- pedidos malformados ----------

    @Test
    @WithMockUser("ana@teste.com")
    void papelInvalidoNaEquipeDa400ComPaginaAmigavel() throws Exception {
        mvc.perform(post("/projetos/" + projeto.getId() + "/equipe").with(csrf())
                        .param("email", "ana@teste.com").param("papel", "XYZ"))
                .andExpect(status().isBadRequest())
                .andExpect(view().name("error"))
                .andExpect(content().string(Matchers.containsString("Pedido inválido")));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void parametroFaltandoDa400() throws Exception {
        mvc.perform(post("/projetos/" + projeto.getId() + "/equipe").with(csrf()).param("email", "x@teste.com"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(Matchers.containsString("Pedido inválido")));
        mvc.perform(post("/projetos/" + projeto.getId() + "/equipe").with(csrf()).param("papel", "GERENTE"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/conta/nome").with(csrf()))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void idNaoNumericoEDataTortaNosParametrosDao400() throws Exception {
        mvc.perform(get("/projetos/abc")).andExpect(status().isBadRequest());
        mvc.perform(post("/catalogo").with(csrf()).param("tipo", "INEXISTENTE").param("nome", "X"))
                .andExpect(status().isBadRequest());
    }

    // ---------- download ----------

    @Test
    @WithMockUser("ana@teste.com")
    void downloadComContentTypeNuloBaixaComoBinario() throws Exception {
        Documento doc = documento(null);

        mvc.perform(get("/documentos/" + doc.getId() + "/arquivo"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/octet-stream"));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void downloadComContentTypeInvalidoNaoDaErro500()throws Exception {
        Documento doc = documento("foo");   // não é um tipo MIME válido (sem barra)

        var resultado = mvc.perform(get("/documentos/" + doc.getId() + "/arquivo")).andReturn();

        assertTrue(resultado.getResponse().getStatus() < 500,
                "status inesperado: " + resultado.getResponse().getStatus());
    }
}

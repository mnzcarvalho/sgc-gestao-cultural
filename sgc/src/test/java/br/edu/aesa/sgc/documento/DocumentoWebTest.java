package br.edu.aesa.sgc.documento;

import br.edu.aesa.sgc.catalogo.OpcaoRepository;
import br.edu.aesa.sgc.contato.Contato;
import br.edu.aesa.sgc.contato.ContatoRepository;
import br.edu.aesa.sgc.projeto.Integrante;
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
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static br.edu.aesa.sgc.TestesApoio.categoria;
import static br.edu.aesa.sgc.TestesApoio.integrante;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Documentos por pessoa e as regras de cada papel. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class DocumentoWebTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired DocumentoRepository documentos;
    @Autowired ArmazenamentoDeArquivos armazenamento;
    @Autowired OpcaoRepository opcoes;
    @Autowired ContatoRepository contatos;

    Usuario ana;     // criadora
    Usuario bruno;   // gerente
    Usuario carla;   // colaboradora
    Usuario davi;    // colaborador
    Usuario eva;     // de fora
    Projeto projeto;

    @BeforeEach
    void preparar() {
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
        bruno = usuarios.save(new Usuario("Bruno", "bruno@teste.com", "hash"));
        carla = usuarios.save(new Usuario("Carla", "carla@teste.com", "hash"));
        davi = usuarios.save(new Usuario("Davi", "davi@teste.com", "hash"));
        eva = usuarios.save(new Usuario("Eva", "eva@teste.com", "hash"));
        projeto = new Projeto("Festival", null, null);
        projeto.adicionarPessoa(ana, Papel.CRIADOR);
        projeto.adicionarPessoa(bruno, Papel.GERENTE);
        projeto.adicionarPessoa(carla, Papel.COLABORADOR);
        projeto.adicionarPessoa(davi, Papel.COLABORADOR);
        projeto = projetos.saveAndFlush(projeto);
    }

    private Documento docDe(Integrante dono, String categoria, String nomeArquivo) {
        var arquivo = new MockMultipartFile("arquivo", nomeArquivo, "application/pdf", ("conteudo de " + categoria).getBytes());
        String guardado = armazenamento.guardar(arquivo);
        return documentos.saveAndFlush(new Documento(projeto, dono, categoria(opcoes, categoria), nomeArquivo, guardado,
                "application/pdf", arquivo.getSize(), null, LocalDateTime.now()));
    }

    private Documento docDe(Usuario dono, String categoria) {
        return docDe(integrante(projeto, dono), categoria, categoria + ".pdf");
    }

    private Documento docDe(Usuario dono, String categoria, String nomeArquivo) {
        return docDe(integrante(projeto, dono), categoria, nomeArquivo);
    }

    /** Cria uma pessoa na agenda particular de quem for informado e a coloca na equipe do projeto. */
    private Integrante contatoNaEquipe(Usuario dono, String nome) {
        Contato c = contatos.save(new Contato(dono, nome, null, null, null));
        Integrante i = projeto.adicionarContato(c);
        projetos.flush();
        return i;
    }

    private MockMultipartHttpServletRequestBuilder envio(String categoria, String nomeArquivo) {
        return (MockMultipartHttpServletRequestBuilder) multipart("/projetos/" + projeto.getId() + "/documentos")
                .file(new MockMultipartFile("arquivo", nomeArquivo, "application/pdf", "abc".getBytes()))
                .param("categoriaId", categoria == null ? "" : categoria(opcoes, categoria).getId().toString())
                .with(csrf());
    }

    private String idDe(Usuario u) {
        return integrante(projeto, u).getId().toString();
    }

    // ---------- enviar ----------

    @Test
    @WithMockUser("carla@teste.com")
    void colaboradorEnviaDocumentoEmSeuProprioNome() throws Exception {
        mvc.perform(envio("RG", "rg.pdf").param("validade", "2030-01-31"))
                .andExpect(flash().attributeExists("msg"));

        var docs = documentos.findByProjetoIdOrderByEnviadoEmDesc(projeto.getId());
        assertEquals(1, docs.size());
        assertTrue(docs.get(0).getDono().ehUsuario(carla.getId()));
        assertEquals("RG", docs.get(0).getTipo());
        assertEquals(LocalDate.of(2030, 1, 31), docs.get(0).getValidade());
    }

    @Test
    @WithMockUser("carla@teste.com")
    void colaboradorNaoEnviaEmNomeDeOutraPessoa() throws Exception {
        mvc.perform(envio("RG", "rg.pdf").param("donoId", idDe(davi)))
                .andExpect(status().isForbidden());
        assertTrue(documentos.findByProjetoIdOrderByEnviadoEmDesc(projeto.getId()).isEmpty());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void gerenteEnviaEmNomeDeQualquerPessoaComLogin() throws Exception {
        mvc.perform(envio("Currículo", "cv.pdf").param("donoId", idDe(davi)))
                .andExpect(flash().attributeExists("msg"));
        assertTrue(documentos.findByProjetoIdOrderByEnviadoEmDesc(projeto.getId()).get(0).getDono().ehUsuario(davi.getId()));
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void naoEnviaEmNomeDeQuemNaoEstaNoProjeto() throws Exception {
        mvc.perform(envio("RG", "rg.pdf").param("donoId", "999999"))
                .andExpect(flash().attributeExists("erro"));
        assertTrue(documentos.findByProjetoIdOrderByEnviadoEmDesc(projeto.getId()).isEmpty());
    }

    @Test
    @WithMockUser("carla@teste.com")
    void arquivoComExtensaoPerigosaEhRecusado() throws Exception {
        mvc.perform(envio("Programa", "virus.exe")).andExpect(flash().attributeExists("erro"));
        mvc.perform(envio("Sem extensão", "arquivo")).andExpect(flash().attributeExists("erro"));
        assertTrue(documentos.findByProjetoIdOrderByEnviadoEmDesc(projeto.getId()).isEmpty());
    }

    @Test
    @WithMockUser("carla@teste.com")
    void semCategoriaEhRecusado() throws Exception {
        mvc.perform(envio(null, "rg.pdf")).andExpect(flash().attributeExists("erro"));
        assertTrue(documentos.findByProjetoIdOrderByEnviadoEmDesc(projeto.getId()).isEmpty());
    }

    @Test
    @WithMockUser("carla@teste.com")
    void categoriaDeOutraPessoaNaoPodeSerUsada() throws Exception {
        var alheia = opcoes.save(new br.edu.aesa.sgc.catalogo.Opcao("Categoria secreta da Eva",
                br.edu.aesa.sgc.catalogo.TipoOpcao.CATEGORIA_DOC, eva));
        mvc.perform(multipart("/projetos/" + projeto.getId() + "/documentos")
                        .file(new MockMultipartFile("arquivo", "rg.pdf", "application/pdf", "abc".getBytes()))
                        .param("categoriaId", alheia.getId().toString()).with(csrf()))
                .andExpect(flash().attributeExists("erro"));
        assertTrue(documentos.findByProjetoIdOrderByEnviadoEmDesc(projeto.getId()).isEmpty());
    }

    @Test
    @WithMockUser("eva@teste.com")
    void quemNaoEhDoProjetoNaoEnviaNemVe() throws Exception {
        mvc.perform(envio("RG", "rg.pdf")).andExpect(status().isNotFound());
        mvc.perform(get("/projetos/" + projeto.getId() + "/documentos")).andExpect(status().isNotFound());
    }

    // ---------- ver e baixar ----------

    @Test
    @WithMockUser("carla@teste.com")
    void colaboradorVeSoOsProprios() throws Exception {
        docDe(carla, "RG", "rg-da-carla.pdf");
        docDe(davi, "CPF", "cpf-do-davi.pdf");

        mvc.perform(get("/projetos/" + projeto.getId() + "/documentos"))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("rg-da-carla.pdf")))
                .andExpect(content().string(Matchers.not(Matchers.containsString("cpf-do-davi.pdf"))));
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void gerenteVeTodosDasPessoasComLogin() throws Exception {
        docDe(carla, "RG", "rg-da-carla.pdf");
        docDe(davi, "CPF", "cpf-do-davi.pdf");

        mvc.perform(get("/projetos/" + projeto.getId() + "/documentos"))
                .andExpect(content().string(Matchers.allOf(
                        Matchers.containsString("rg-da-carla.pdf"), Matchers.containsString("cpf-do-davi.pdf"))));
    }

    @Test
    @WithMockUser("carla@teste.com")
    void baixaOProprioArquivoMasNaoODeOutro() throws Exception {
        Documento meu = docDe(carla, "meu");
        Documento dele = docDe(davi, "dele");

        mvc.perform(get("/documentos/" + meu.getId() + "/arquivo"))
                .andExpect(status().isOk())
                .andExpect(content().string("conteudo de meu"))
                .andExpect(header().string("Content-Disposition", Matchers.containsString("attachment")));
        mvc.perform(get("/documentos/" + dele.getId() + "/arquivo")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser("eva@teste.com")
    void quemNaoEhDoProjetoNaoBaixa() throws Exception {
        Documento doc = docDe(carla, "secreto");
        mvc.perform(get("/documentos/" + doc.getId() + "/arquivo")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser("carla@teste.com")
    void downloadUsaOTipoDaExtensaoENaoODoNavegador() throws Exception {
        mvc.perform(multipart("/projetos/" + projeto.getId() + "/documentos")
                .file(new MockMultipartFile("arquivo", "rg.pdf", "foo", "abc".getBytes()))   // content-type inválido
                .param("categoriaId", categoria(opcoes, "RG").getId().toString()).with(csrf()));

        Documento doc = documentos.findByProjetoIdOrderByEnviadoEmDesc(projeto.getId()).get(0);
        assertEquals("application/pdf", doc.getContentType());
        mvc.perform(get("/documentos/" + doc.getId() + "/arquivo"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"));
    }

    // ---------- editar e excluir ----------

    @Test
    @WithMockUser("carla@teste.com")
    void colaboradorEditaEExcluiOProprio() throws Exception {
        Documento doc = docDe(carla, "RG");
        var novaCategoria = categoria(opcoes, "RG novo");

        mvc.perform(post("/documentos/" + doc.getId()).with(csrf())
                        .param("categoriaId", novaCategoria.getId().toString()).param("validade", "2029-05-10"))
                .andExpect(flash().attributeExists("msg"));
        Documento editado = documentos.findById(doc.getId()).orElseThrow();
        assertEquals("RG novo", editado.getTipo());
        assertEquals(LocalDate.of(2029, 5, 10), editado.getValidade());

        mvc.perform(post("/documentos/" + doc.getId() + "/excluir").with(csrf()))
                .andExpect(flash().attributeExists("msg"));
        assertTrue(documentos.findById(doc.getId()).isEmpty());
    }

    @Test
    @WithMockUser("carla@teste.com")
    void colaboradorNaoEditaNemExcluiDocumentoDeOutro() throws Exception {
        Documento dele = docDe(davi, "RG");
        var outra = categoria(opcoes, "Invadido");

        mvc.perform(post("/documentos/" + dele.getId()).with(csrf()).param("categoriaId", outra.getId().toString()))
                .andExpect(status().isNotFound());
        mvc.perform(post("/documentos/" + dele.getId() + "/excluir").with(csrf())).andExpect(status().isNotFound());
        assertEquals("RG", documentos.findById(dele.getId()).orElseThrow().getTipo());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void gerenteExcluiDocumentoDeQualquerPessoaComLogin() throws Exception {
        Documento doc = docDe(davi, "RG");
        mvc.perform(post("/documentos/" + doc.getId() + "/excluir").with(csrf()))
                .andExpect(flash().attributeExists("msg"));
        assertTrue(documentos.findById(doc.getId()).isEmpty());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void criadorEditaDocumentoDeQualquerPessoa() throws Exception {
        Documento doc = docDe(davi, "RG");
        var corrigida = categoria(opcoes, "RG corrigido");
        mvc.perform(post("/documentos/" + doc.getId()).with(csrf()).param("categoriaId", corrigida.getId().toString()))
                .andExpect(flash().attributeExists("msg"));
        assertEquals("RG corrigido", documentos.findById(doc.getId()).orElseThrow().getTipo());
    }

    // ---------- pessoas da agenda particular (sem login) ----------

    @Test
    @WithMockUser("ana@teste.com")
    void criadorEnviaDocumentoEmNomeDeContatoDaPropriaAgenda() throws Exception {
        Integrante musico = contatoNaEquipe(ana, "Zé Músico");

        mvc.perform(envio("RG", "rg-ze.pdf").param("donoId", musico.getId().toString()))
                .andExpect(flash().attributeExists("msg"));

        var docs = documentos.findByProjetoIdOrderByEnviadoEmDesc(projeto.getId());
        assertEquals(1, docs.size());
        assertEquals("Zé Músico", docs.get(0).getDono().getNome());
        assertNull(docs.get(0).getDono().getUsuario());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void documentosDeContatoSoAparecemParaQuemCadastrouOContato() throws Exception {
        Integrante musico = contatoNaEquipe(ana, "Zé Músico");
        docDe(musico, "RG", "rg-do-ze.pdf");

        mvc.perform(get("/projetos/" + projeto.getId() + "/documentos"))
                .andExpect(content().string(Matchers.containsString("rg-do-ze.pdf")));
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void gerenteNaoVeNemBaixaDocumentoDeContatoDaAgendaDoCriador() throws Exception {
        Integrante musico = contatoNaEquipe(ana, "Zé Músico");
        Documento doc = docDe(musico, "RG", "rg-do-ze.pdf");

        mvc.perform(get("/projetos/" + projeto.getId() + "/documentos"))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.not(Matchers.containsString("rg-do-ze.pdf"))))
                .andExpect(content().string(Matchers.not(Matchers.containsString("Zé Músico"))));
        mvc.perform(get("/documentos/" + doc.getId() + "/arquivo")).andExpect(status().isNotFound());
        mvc.perform(post("/documentos/" + doc.getId() + "/excluir").with(csrf())).andExpect(status().isNotFound());
        assertTrue(documentos.findById(doc.getId()).isPresent());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void gerenteNaoEnviaEmNomeDeContatoDeOutraAgenda() throws Exception {
        Integrante musico = contatoNaEquipe(ana, "Zé Músico");

        mvc.perform(envio("RG", "rg.pdf").param("donoId", musico.getId().toString()))
                .andExpect(flash().attributeExists("erro"));
        assertTrue(documentos.findByProjetoIdOrderByEnviadoEmDesc(projeto.getId()).isEmpty());
    }

    @Test
    @WithMockUser("carla@teste.com")
    void colaboradorNaoEnviaEmNomeDeContato() throws Exception {
        Integrante musico = contatoNaEquipe(ana, "Zé Músico");

        mvc.perform(envio("RG", "rg.pdf").param("donoId", musico.getId().toString()))
                .andExpect(flash().attributeExists("erro"));
        assertTrue(documentos.findByProjetoIdOrderByEnviadoEmDesc(projeto.getId()).isEmpty());
    }
}

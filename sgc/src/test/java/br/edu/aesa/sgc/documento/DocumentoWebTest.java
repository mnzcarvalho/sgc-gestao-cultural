package br.edu.aesa.sgc.documento;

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
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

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

    private Documento docDe(Usuario dono, String tipo) {
        var arquivo = new MockMultipartFile("arquivo", tipo + ".pdf", "application/pdf", ("conteudo de " + tipo).getBytes());
        String guardado = armazenamento.guardar(arquivo);
        return documentos.saveAndFlush(new Documento(projeto, dono, tipo, tipo + ".pdf", guardado,
                "application/pdf", arquivo.getSize(), null, LocalDateTime.now()));
    }

    private org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder envio(String tipo, String nomeArquivo) {
        return (org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder)
                multipart("/projetos/" + projeto.getId() + "/documentos")
                        .file(new MockMultipartFile("arquivo", nomeArquivo, "application/pdf", "abc".getBytes()))
                        .param("tipo", tipo).with(csrf());
    }

    // ---------- enviar ----------

    @Test
    @WithMockUser("carla@teste.com")
    void colaboradorEnviaDocumentoEmSeuProprioNome() throws Exception {
        mvc.perform(envio("RG", "rg.pdf").param("validade", "2030-01-31"))
                .andExpect(flash().attributeExists("msg"));

        var docs = documentos.findByProjetoIdOrderByEnviadoEmDesc(projeto.getId());
        assertEquals(1, docs.size());
        assertEquals(carla.getId(), docs.get(0).getDono().getId());
        assertEquals(LocalDate.of(2030, 1, 31), docs.get(0).getValidade());
    }

    @Test
    @WithMockUser("carla@teste.com")
    void colaboradorNaoEnviaEmNomeDeOutraPessoa() throws Exception {
        mvc.perform(envio("RG", "rg.pdf").param("donoId", davi.getId().toString()))
                .andExpect(status().isForbidden());
        assertTrue(documentos.findByProjetoIdOrderByEnviadoEmDesc(projeto.getId()).isEmpty());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void gerenteEnviaEmNomeDeQualquerPessoaDaEquipe() throws Exception {
        mvc.perform(envio("Currículo", "cv.pdf").param("donoId", davi.getId().toString()))
                .andExpect(flash().attributeExists("msg"));
        assertEquals(davi.getId(), documentos.findByProjetoIdOrderByEnviadoEmDesc(projeto.getId()).get(0).getDono().getId());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void naoEnviaEmNomeDeQuemNaoEstaNoProjeto() throws Exception {
        mvc.perform(envio("RG", "rg.pdf").param("donoId", eva.getId().toString()))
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
    void tipoEmBrancoEhRecusado() throws Exception {
        mvc.perform(envio("   ", "rg.pdf")).andExpect(flash().attributeExists("erro"));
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
        docDe(carla, "Documento da Carla");
        docDe(davi, "Documento do Davi");

        mvc.perform(get("/projetos/" + projeto.getId() + "/documentos"))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Documento da Carla")))
                .andExpect(content().string(Matchers.not(Matchers.containsString("Documento do Davi"))));
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void gerenteVeTodos() throws Exception {
        docDe(carla, "Documento da Carla");
        docDe(davi, "Documento do Davi");

        mvc.perform(get("/projetos/" + projeto.getId() + "/documentos"))
                .andExpect(content().string(Matchers.allOf(
                        Matchers.containsString("Documento da Carla"), Matchers.containsString("Documento do Davi"))));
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

    // ---------- editar e excluir ----------

    @Test
    @WithMockUser("carla@teste.com")
    void colaboradorEditaEExcluiOProprio() throws Exception {
        Documento doc = docDe(carla, "RG");

        mvc.perform(post("/documentos/" + doc.getId()).with(csrf()).param("tipo", "RG novo").param("validade", "2029-05-10"))
                .andExpect(flash().attributeExists("msg"));
        Documento editado = documentos.findById(doc.getId()).orElseThrow();
        assertEquals("RG novo", editado.getTipo());
        assertEquals(LocalDate.of(2029, 5, 10), editado.getValidade());

        mvc.perform(post("/documentos/" + doc.getId() + "/excluir").with(csrf()))
                .andExpect(flash().attributeExists("msg"));
        assertTrue(documentos.findById(doc.getId()).isEmpty());
        assertThrows(Exception.class, () -> armazenamento.abrir(doc.getNomeArmazenado()));
    }

    @Test
    @WithMockUser("carla@teste.com")
    void colaboradorNaoEditaNemExcluiDocumentoDeOutro() throws Exception {
        Documento dele = docDe(davi, "RG");

        mvc.perform(post("/documentos/" + dele.getId()).with(csrf()).param("tipo", "Invadido")).andExpect(status().isNotFound());
        mvc.perform(post("/documentos/" + dele.getId() + "/excluir").with(csrf())).andExpect(status().isNotFound());
        assertEquals("RG", documentos.findById(dele.getId()).orElseThrow().getTipo());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void gerenteExcluiDocumentoDeQualquerPessoa() throws Exception {
        Documento doc = docDe(davi, "RG");
        mvc.perform(post("/documentos/" + doc.getId() + "/excluir").with(csrf()))
                .andExpect(flash().attributeExists("msg"));
        assertTrue(documentos.findById(doc.getId()).isEmpty());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void criadorEditaDocumentoDeQualquerPessoa() throws Exception {
        Documento doc = docDe(davi, "RG");
        mvc.perform(post("/documentos/" + doc.getId()).with(csrf()).param("tipo", "RG corrigido"))
                .andExpect(flash().attributeExists("msg"));
        assertEquals("RG corrigido", documentos.findById(doc.getId()).orElseThrow().getTipo());
    }
}

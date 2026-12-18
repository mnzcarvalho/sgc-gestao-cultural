package br.edu.aesa.sgc.acesso;

import br.edu.aesa.sgc.TestesApoio;
import br.edu.aesa.sgc.catalogo.Opcao;
import br.edu.aesa.sgc.catalogo.OpcaoRepository;
import br.edu.aesa.sgc.contato.Contato;
import br.edu.aesa.sgc.contato.ContatoRepository;
import br.edu.aesa.sgc.documento.Documento;
import br.edu.aesa.sgc.documento.DocumentoRepository;
import br.edu.aesa.sgc.edital.Edital;
import br.edu.aesa.sgc.edital.EditalRepository;
import br.edu.aesa.sgc.projeto.Integrante;
import br.edu.aesa.sgc.projeto.Papel;
import br.edu.aesa.sgc.projeto.Participacao;
import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.projeto.ProjetoRepository;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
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
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Ana é criadora do projeto A e colaboradora do B (criado por Bruno). Usa ids do B em URLs do A (e vice-versa)
 * e confere que nada vaza nem muda.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AcessoCruzadoWebTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired DocumentoRepository documentos;
    @Autowired EditalRepository editais;
    @Autowired OpcaoRepository opcoes;
    @Autowired ContatoRepository contatos;

    Usuario ana, bruno, carla, eva;
    Projeto a, b;
    Edital editalB;

    @BeforeEach
    void preparar() {
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
        bruno = usuarios.save(new Usuario("Bruno", "bruno@teste.com", "hash"));
        carla = usuarios.save(new Usuario("Carla", "carla@teste.com", "hash"));
        eva = usuarios.save(new Usuario("Eva", "eva@teste.com", "hash"));
        a = new Projeto("Projeto A", null, null);
        a.adicionarPessoa(ana, Papel.CRIADOR);
        a = projetos.saveAndFlush(a);
        b = new Projeto("Projeto B", null, null);
        b.adicionarPessoa(bruno, Papel.CRIADOR);
        b.adicionarPessoa(ana, Papel.COLABORADOR);
        b.adicionarPessoa(carla, Papel.GERENTE);
        b = projetos.saveAndFlush(b);
        editalB = editais.saveAndFlush(new Edital(b, "Edital B", "Orgão", LocalDate.now().plusDays(60), null, List.of("RG")));
    }

    private Projeto recarregarB() {
        return projetos.findVisivel(b.getId(), bruno.getId()).orElseThrow();
    }

    private Participacao participacaoDeB(Usuario u, Papel papel) {
        return recarregarB().getParticipacoes().stream()
                .filter(p -> p.getUsuario().getId().equals(u.getId()) && p.getPapel() == papel).findFirst().orElseThrow();
    }

    private Integrante contatoNoB(Usuario dono, String nome) {
        Contato c = contatos.save(new Contato(dono, nome, null, null, null));
        Projeto atual = recarregarB();
        Integrante i = atual.adicionarContato(c);
        projetos.flush();
        return i;
    }

    private Documento docDeB(Integrante dono) {
        return documentos.saveAndFlush(new Documento(b, dono, TestesApoio.categoria(opcoes, "RG"), "rg-b.pdf",
                "arq-b-" + System.nanoTime() + ".pdf", "application/pdf", 1, null, LocalDateTime.now()));
    }

    // ---------- equipe ----------

    @Test
    @WithMockUser("ana@teste.com")
    void removerParticipacaoDeOutroProjetoPelaUrlDoMeuDaErroEPreservaAOriginal() throws Exception {
        Long idCarlaEmB = participacaoDeB(carla, Papel.GERENTE).getId();

        mvc.perform(post("/projetos/" + a.getId() + "/equipe/" + idCarlaEmB + "/remover").with(csrf()))
                .andExpect(redirectedUrl("/projetos/" + a.getId() + "/equipe"))
                .andExpect(flash().attributeExists("erro"));

        projetos.flush();
        assertTrue(recarregarB().temPapel(carla.getId(), Papel.GERENTE));
        assertEquals(3, recarregarB().getParticipacoes().size());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void adicionarPessoaEmBPorQuemEhSoColaboradoraEhProibido() throws Exception {
        mvc.perform(post("/projetos/" + b.getId() + "/equipe").with(csrf())
                        .param("email", "eva@teste.com").param("papel", "COLABORADOR"))
                .andExpect(status().isForbidden());
        assertFalse(recarregarB().participa(eva.getId()));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void funcoesDeIntegranteDeBPelaUrlDeADaErroENaoMudaNada() throws Exception {
        Integrante deCarla = TestesApoio.integrante(recarregarB(), carla);
        Opcao funcao = TestesApoio.funcao(opcoes, "Cinegrafista");

        mvc.perform(post("/projetos/" + a.getId() + "/integrantes/" + deCarla.getId() + "/funcoes").with(csrf())
                        .param("funcoes", funcao.getId().toString()))
                .andExpect(flash().attributeExists("erro"));

        assertTrue(TestesApoio.integrante(recarregarB(), carla).getFuncoes().isEmpty());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void telaDeFuncoesDeIntegranteDeBPelaUrlDeARedirecionaComErro() throws Exception {
        Integrante deCarla = TestesApoio.integrante(recarregarB(), carla);

        mvc.perform(get("/projetos/" + a.getId() + "/integrantes/" + deCarla.getId() + "/funcoes"))
                .andExpect(redirectedUrl("/projetos/" + a.getId() + "/equipe"))
                .andExpect(flash().attributeExists("erro"));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void removerContatoDeBPelaUrlDeAEhRecusado() throws Exception {
        Integrante contatoDoBruno = contatoNoB(bruno, "Fulano do Bruno");

        mvc.perform(post("/projetos/" + a.getId() + "/integrantes/" + contatoDoBruno.getId() + "/remover").with(csrf()))
                .andExpect(flash().attributeExists("erro"));

        assertTrue(recarregarB().integrante(contatoDoBruno.getId()).isPresent());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void removerMeuProprioContatoDeBPelaUrlDeATambemEhRecusado() throws Exception {
        Integrante meuContato = contatoNoB(ana, "Contato da Ana");

        mvc.perform(post("/projetos/" + a.getId() + "/integrantes/" + meuContato.getId() + "/remover").with(csrf()))
                .andExpect(flash().attributeExists("erro"));

        assertTrue(recarregarB().integrante(meuContato.getId()).isPresent());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void removerIntegranteComLoginDeBPelaUrlDeAEhRecusado() throws Exception {
        Integrante deCarla = TestesApoio.integrante(recarregarB(), carla);

        mvc.perform(post("/projetos/" + a.getId() + "/integrantes/" + deCarla.getId() + "/remover").with(csrf()))
                .andExpect(flash().attributeExists("erro"));

        assertTrue(recarregarB().integrante(deCarla.getId()).isPresent());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void colaboradoraDeBNaoMudaFuncoesDeOutrosEmB() throws Exception {
        Integrante deCarla = TestesApoio.integrante(recarregarB(), carla);
        mvc.perform(post("/projetos/" + b.getId() + "/integrantes/" + deCarla.getId() + "/funcoes").with(csrf()))
                .andExpect(status().isForbidden());
    }

    // ---------- documentos ----------

    @Test
    @WithMockUser("ana@teste.com")
    void enviarDocumentoEmAComDonoDeBEhRecusado() throws Exception {
        Integrante deCarla = TestesApoio.integrante(recarregarB(), carla);

        mvc.perform(multipart("/projetos/" + a.getId() + "/documentos")
                        .file(new MockMultipartFile("arquivo", "rg.pdf", "application/pdf", "abc".getBytes()))
                        .param("categoriaId", TestesApoio.categoria(opcoes, "RG").getId().toString())
                        .param("donoId", deCarla.getId().toString()).with(csrf()))
                .andExpect(flash().attributeExists("erro"));

        assertTrue(documentos.findByProjetoIdOrderByEnviadoEmDesc(a.getId()).isEmpty());
        assertTrue(documentos.findByProjetoIdOrderByEnviadoEmDesc(b.getId()).isEmpty());
    }

    @Test
    @WithMockUser("eva@teste.com")
    void quemNaoParticipaDeBNaoBaixaNemEditaNemExcluiDocumentoDeB() throws Exception {
        Documento doc = docDeB(TestesApoio.integrante(recarregarB(), carla));

        mvc.perform(get("/documentos/" + doc.getId() + "/arquivo")).andExpect(status().isNotFound());
        mvc.perform(get("/documentos/" + doc.getId() + "/editar")).andExpect(status().isNotFound());
        mvc.perform(post("/documentos/" + doc.getId() + "/excluir").with(csrf())).andExpect(status().isNotFound());

        assertTrue(documentos.findById(doc.getId()).isPresent());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void gestoraDeAMasColaboradoraDeBNaoVeDocumentoDeOutroEmB() throws Exception {
        Documento doc = docDeB(TestesApoio.integrante(recarregarB(), carla));

        mvc.perform(get("/documentos/" + doc.getId() + "/arquivo")).andExpect(status().isNotFound());
        mvc.perform(post("/documentos/" + doc.getId() + "/excluir").with(csrf())).andExpect(status().isNotFound());
        assertTrue(documentos.findById(doc.getId()).isPresent());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void documentoDeContatoDoBrunoEmBNaoEhVisivelParaAna() throws Exception {
        Documento doc = docDeB(contatoNoB(bruno, "Fulano do Bruno"));

        mvc.perform(get("/documentos/" + doc.getId() + "/arquivo")).andExpect(status().isNotFound());
        mvc.perform(get("/projetos/" + b.getId() + "/documentos"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("rg-b.pdf"))));
    }

    @Test
    @WithMockUser("eva@teste.com")
    void documentoDeAnaEmAContinuaInvisivelParaEva() throws Exception {
        Documento doc = documentos.saveAndFlush(new Documento(a, TestesApoio.integrante(a, ana),
                TestesApoio.categoria(opcoes, "RG"), "rg-a.pdf", "arq-a-" + System.nanoTime() + ".pdf",
                "application/pdf", 1, null, LocalDateTime.now()));
        mvc.perform(get("/documentos/" + doc.getId() + "/arquivo")).andExpect(status().isNotFound());
    }

    // ---------- editais e projeto ----------

    @Test
    @WithMockUser("eva@teste.com")
    void quemNaoParticipaDeBNaoMexeNoEditalDeB() throws Exception {
        String base = "/editais/" + editalB.getId();
        mvc.perform(get(base)).andExpect(status().isNotFound());
        mvc.perform(get(base + "/editar")).andExpect(status().isNotFound());
        mvc.perform(post(base).with(csrf()).param("nome", "Hackeado").param("prazoInscricao", LocalDate.now().plusDays(5).toString()))
                .andExpect(status().isNotFound());
        mvc.perform(post(base + "/excluir").with(csrf())).andExpect(status().isNotFound());

        Edital depois = editais.findById(editalB.getId()).orElseThrow();
        assertEquals("Edital B", depois.getNome());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void colaboradoraDeBVeOEditalMasNaoEditaNemExclui() throws Exception {
        String base = editalB.getEndereco();
        mvc.perform(get(base)).andExpect(status().isOk());
        mvc.perform(get(base + "/editar")).andExpect(status().isForbidden());
        mvc.perform(post(base + "/excluir").with(csrf())).andExpect(status().isForbidden());
        assertTrue(editais.findById(editalB.getId()).isPresent());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void gestoraDeANaoCadastraEditalEmB() throws Exception {
        mvc.perform(get("/projetos/" + b.getId() + "/editais/novo")).andExpect(status().isForbidden());
        mvc.perform(post("/projetos/" + b.getId() + "/editais").with(csrf())
                        .param("nome", "Intruso").param("prazoInscricao", LocalDate.now().plusDays(10).toString()))
                .andExpect(status().isForbidden());
        assertEquals(1, editais.findByProjetoIdOrderByPrazoInscricaoAsc(b.getId()).size());
    }

    @Test
    @WithMockUser("eva@teste.com")
    void quemNaoParticipaNaoVeOsProjetosNemSuasListas() throws Exception {
        for (Projeto p : List.of(a, b)) {
            mvc.perform(get("/projetos/" + p.getId())).andExpect(status().isNotFound());
            mvc.perform(get("/projetos/" + p.getId() + "/editais")).andExpect(status().isNotFound());
            mvc.perform(get("/projetos/" + p.getId() + "/documentos")).andExpect(status().isNotFound());
        }
    }

    @Test
    @WithMockUser("ana@teste.com")
    void editarProjetoBPorQuemEhColaboradoraEhProibidoENaoMuda() throws Exception {
        mvc.perform(post("/projetos/" + b.getId()).with(csrf()).param("nome", "Renomeado"))
                .andExpect(status().isForbidden());
        assertEquals("Projeto B", recarregarB().getNome());
    }
}

package br.edu.aesa.sgc.duplicacao;

import br.edu.aesa.sgc.documento.Documento;
import br.edu.aesa.sgc.documento.DocumentoRepository;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Duplicar projeto, equipe e editais. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class DuplicacaoWebTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired EditalRepository editais;
    @Autowired DocumentoRepository documentos;
    @Autowired br.edu.aesa.sgc.catalogo.OpcaoRepository opcoes;

    Usuario ana, bruno, carla, eva;
    Projeto original;

    @BeforeEach
    void preparar() {
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
        bruno = usuarios.save(new Usuario("Bruno", "bruno@teste.com", "hash"));
        carla = usuarios.save(new Usuario("Carla", "carla@teste.com", "hash"));
        eva = usuarios.save(new Usuario("Eva", "eva@teste.com", "hash"));
        original = new Projeto("Festival 2026", "Descrição do festival", LocalDate.of(2026, 12, 1));
        original.adicionarPessoa(ana, Papel.CRIADOR);
        original.adicionarPessoa(bruno, Papel.GERENTE);
        original.adicionarPessoa(carla, Papel.COLABORADOR);
        original = projetos.saveAndFlush(original);
        editais.saveAndFlush(new Edital(original, "Edital A", "Orgão", LocalDate.of(2027, 2, 2), "https://a.gov.br", List.of("RG", "CV")));
        documentos.saveAndFlush(new Documento(original, br.edu.aesa.sgc.TestesApoio.integrante(original, carla),
                br.edu.aesa.sgc.TestesApoio.categoria(opcoes, "RG"), "rg.pdf", "arq-1", "application/pdf", 1, null, LocalDateTime.now()));
    }

    private Projeto copiaDe(Usuario criador) {
        return projetos.findDoUsuario(criador.getId()).stream()
                .filter(p -> !p.getId().equals(original.getId())).findFirst().orElseThrow();
    }

    private Projeto comEquipe(Projeto p, Usuario quem) {
        return projetos.findVisivel(p.getId(), quem.getId()).orElseThrow();
    }

    @Test
    @WithMockUser("ana@teste.com")
    void criadorDuplicaComEquipeEEditaisMasSemDocumentos() throws Exception {
        mvc.perform(post("/projetos/" + original.getId() + "/duplicar").with(csrf())
                        .param("nome", "Festival 2027").param("copiarEquipe", "true").param("copiarEditais", "true"))
                .andExpect(status().is3xxRedirection());

        Projeto copia = comEquipe(copiaDe(ana), ana);
        assertEquals("Festival 2027", copia.getNome());
        assertEquals("Descrição do festival", copia.getDescricao());
        assertNull(copia.getPrazoFinal());
        assertTrue(copia.temPapel(ana.getId(), Papel.CRIADOR));
        assertTrue(copia.temPapel(bruno.getId(), Papel.GERENTE));
        assertTrue(copia.temPapel(carla.getId(), Papel.COLABORADOR));
        assertEquals(3, copia.getParticipacoes().size());

        var editaisCopiados = editais.findByProjetoIdOrderByPrazoInscricaoAsc(copia.getId());
        assertEquals(1, editaisCopiados.size());
        assertEquals(List.of("RG", "CV"), editaisCopiados.get(0).getDocumentosExigidos());
        assertTrue(documentos.findByProjetoIdOrderByEnviadoEmDesc(copia.getId()).isEmpty());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void semMarcarOpcoesCopiaSoOProjeto() throws Exception {
        mvc.perform(post("/projetos/" + original.getId() + "/duplicar").with(csrf()).param("nome", "Só eu"))
                .andExpect(status().is3xxRedirection());

        Projeto copia = comEquipe(copiaDe(ana), ana);
        assertEquals(1, copia.getParticipacoes().size());
        assertTrue(editais.findByProjetoIdOrderByPrazoInscricaoAsc(copia.getId()).isEmpty());
        assertTrue(projetos.findDoUsuario(bruno.getId()).stream().noneMatch(p -> p.getNome().equals("Só eu")));
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void gerenteDuplicaEViraCriadorEOCriadorAntigoViraGerente() throws Exception {
        mvc.perform(post("/projetos/" + original.getId() + "/duplicar").with(csrf())
                        .param("nome", "Cópia do Bruno").param("copiarEquipe", "true"))
                .andExpect(status().is3xxRedirection());

        Projeto copia = comEquipe(copiaDe(bruno), bruno);
        assertTrue(copia.temPapel(bruno.getId(), Papel.CRIADOR));
        assertFalse(copia.temPapel(bruno.getId(), Papel.GERENTE));
        assertTrue(copia.temPapel(ana.getId(), Papel.GERENTE));
        assertFalse(copia.temPapel(ana.getId(), Papel.CRIADOR));
        assertTrue(copia.temPapel(carla.getId(), Papel.COLABORADOR));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void duplicarNaoMexeNoProjetoOriginal() throws Exception {
        mvc.perform(post("/projetos/" + original.getId() + "/duplicar").with(csrf())
                .param("nome", "Outra").param("copiarEquipe", "true").param("copiarEditais", "true"));

        Projeto antigo = comEquipe(original, ana);
        assertEquals("Festival 2026", antigo.getNome());
        assertEquals(3, antigo.getParticipacoes().size());
        assertEquals(1, editais.findByProjetoIdOrderByPrazoInscricaoAsc(original.getId()).size());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void nomeEmBrancoEhRecusado() throws Exception {
        mvc.perform(post("/projetos/" + original.getId() + "/duplicar").with(csrf()).param("nome", "  "))
                .andExpect(flash().attributeExists("erro"));
        assertEquals(1, projetos.findDoUsuario(ana.getId()).size());
    }

    @Test
    @WithMockUser("carla@teste.com")
    void colaboradorNaoDuplica() throws Exception {
        mvc.perform(get("/projetos/" + original.getId() + "/duplicar")).andExpect(status().isForbidden());
        mvc.perform(post("/projetos/" + original.getId() + "/duplicar").with(csrf()).param("nome", "X"))
                .andExpect(status().isForbidden());
        assertEquals(1, projetos.findDoUsuario(carla.getId()).size());
    }

    @Test
    @WithMockUser("eva@teste.com")
    void quemNaoEhDoProjetoNaoDuplica() throws Exception {
        mvc.perform(post("/projetos/" + original.getId() + "/duplicar").with(csrf()).param("nome", "X"))
                .andExpect(status().isNotFound());
        assertTrue(projetos.findDoUsuario(eva.getId()).isEmpty());
    }
}

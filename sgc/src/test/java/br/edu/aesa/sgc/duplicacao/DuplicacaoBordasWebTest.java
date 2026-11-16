package br.edu.aesa.sgc.duplicacao;

import br.edu.aesa.sgc.TestesApoio;
import br.edu.aesa.sgc.catalogo.Opcao;
import br.edu.aesa.sgc.catalogo.OpcaoRepository;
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
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Casos de borda ao duplicar projetos. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class DuplicacaoBordasWebTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired EditalRepository editais;
    @Autowired OpcaoRepository opcoes;

    Usuario ana, bruno;
    Projeto original;

    @BeforeEach
    void preparar() {
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
        bruno = usuarios.save(new Usuario("Bruno", "bruno@teste.com", "hash"));
        original = new Projeto("Festival 2026", "Desc", null);
        original.adicionarPessoa(ana, Papel.CRIADOR);
        original.adicionarPessoa(ana, Papel.GERENTE);   // Ana é criadora E gerente
        original.adicionarPessoa(bruno, Papel.GERENTE);
        original = projetos.saveAndFlush(original);
    }

    private Projeto copiaDe(Usuario u) {
        return projetos.findDoUsuario(u.getId()).stream()
                .filter(p -> !p.getId().equals(original.getId())).findFirst().orElseThrow();
    }

    private Projeto comEquipe(Projeto p, Usuario u) {
        return projetos.findVisivel(p.getId(), u.getId()).orElseThrow();
    }

    @Test
    @WithMockUser("ana@teste.com")
    void nomeComCentoEVinteECaracteresEhAceito() throws Exception {
        mvc.perform(post("/projetos/" + original.getId() + "/duplicar").with(csrf()).param("nome", "x".repeat(120)))
                .andExpect(status().is3xxRedirection());
        assertEquals(2, projetos.findDoUsuario(ana.getId()).size());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void nomeComCentoEVinteEUmCaracteresEhRecusado() throws Exception {
        mvc.perform(post("/projetos/" + original.getId() + "/duplicar").with(csrf()).param("nome", "x".repeat(121)))
                .andExpect(flash().attributeExists("erro"));
        assertEquals(1, projetos.findDoUsuario(ana.getId()).size());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void criadorEGerenteDoOriginalDuplicadoPorOutroGerenteViraUmUnicoGerente() throws Exception {
        mvc.perform(post("/projetos/" + original.getId() + "/duplicar").with(csrf())
                        .param("nome", "Cópia").param("copiarEquipe", "true"))
                .andExpect(status().is3xxRedirection());

        Projeto copia = comEquipe(copiaDe(bruno), bruno);
        assertTrue(copia.temPapel(ana.getId(), Papel.GERENTE));
        assertFalse(copia.temPapel(ana.getId(), Papel.CRIADOR));
        long papeisDaAna = copia.getParticipacoes().stream().filter(p -> p.getUsuario().getId().equals(ana.getId())).count();
        assertEquals(1, papeisDaAna);
        assertTrue(copia.temPapel(bruno.getId(), Papel.CRIADOR));
        assertEquals(2, copia.getParticipacoes().size());
        assertEquals(2, copia.getIntegrantes().size());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void editalComOrgaoELinkNulosEhCopiado() throws Exception {
        editais.saveAndFlush(new Edital(original, "Edital simples", null, LocalDate.of(2027, 5, 5), null, List.of()));

        mvc.perform(post("/projetos/" + original.getId() + "/duplicar").with(csrf())
                        .param("nome", "Com edital").param("copiarEditais", "true"))
                .andExpect(status().is3xxRedirection());

        var copiados = editais.findByProjetoIdOrderByPrazoInscricaoAsc(copiaDe(ana).getId());
        assertEquals(1, copiados.size());
        assertEquals("Edital simples", copiados.get(0).getNome());
        assertNull(copiados.get(0).getOrgao());
        assertNull(copiados.get(0).getLink());
        assertTrue(copiados.get(0).getDocumentosExigidos().isEmpty());
        assertEquals(LocalDate.of(2027, 5, 5), copiados.get(0).getPrazoInscricao());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void copiaDoEditalEhIndependenteDoOriginal() throws Exception {
        editais.saveAndFlush(new Edital(original, "Edital A", "Orgão", LocalDate.of(2027, 5, 5), "https://a.gov.br", List.of("RG")));

        mvc.perform(post("/projetos/" + original.getId() + "/duplicar").with(csrf())
                .param("nome", "Com edital").param("copiarEditais", "true"));

        var doOriginal = editais.findByProjetoIdOrderByPrazoInscricaoAsc(original.getId());
        var daCopia = editais.findByProjetoIdOrderByPrazoInscricaoAsc(copiaDe(ana).getId());
        assertEquals(1, doOriginal.size());
        assertEquals(1, daCopia.size());
        assertNotEquals(doOriginal.get(0).getId(), daCopia.get(0).getId());
        assertEquals("Orgão", daCopia.get(0).getOrgao());
        assertEquals("https://a.gov.br", daCopia.get(0).getLink());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void semCopiarEquipeNaoCriaIntegrantesAlemDoDuplicador() throws Exception {
        mvc.perform(post("/projetos/" + original.getId() + "/duplicar").with(csrf()).param("nome", "Só Ana"))
                .andExpect(status().is3xxRedirection());

        Projeto copia = comEquipe(copiaDe(ana), ana);
        assertEquals(1, copia.getIntegrantes().size());
        assertTrue(copia.integranteDoUsuario(ana.getId()).isPresent());
        assertTrue(copia.integranteDoUsuario(bruno.getId()).isEmpty());
        assertEquals(1, copia.getParticipacoes().size());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void copiaMantemAsFuncoesDoProprioDuplicadorMesmoSemCopiarEquipe() throws Exception {
        Opcao funcao = TestesApoio.funcao(opcoes, "Produtora");
        Opcao outra = TestesApoio.funcao(opcoes, "Diretora");
        TestesApoio.integrante(original, ana).definirFuncoes(List.of(funcao, outra));
        projetos.flush();

        mvc.perform(post("/projetos/" + original.getId() + "/duplicar").with(csrf()).param("nome", "Com funções"))
                .andExpect(status().is3xxRedirection());

        Projeto copia = comEquipe(copiaDe(ana), ana);
        var funcoes = TestesApoio.integrante(copia, ana).getFuncoes();
        assertEquals(2, funcoes.size());
        assertTrue(funcoes.contains(funcao));
        assertTrue(funcoes.contains(outra));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void copiarEquipeLevaAsFuncoesDosOutros() throws Exception {
        Opcao funcao = TestesApoio.funcao(opcoes, "Cinegrafista");
        TestesApoio.integrante(original, bruno).definirFuncoes(List.of(funcao));
        projetos.flush();

        mvc.perform(post("/projetos/" + original.getId() + "/duplicar").with(csrf())
                        .param("nome", "Equipe toda").param("copiarEquipe", "true"))
                .andExpect(status().is3xxRedirection());

        Projeto copia = comEquipe(copiaDe(ana), ana);
        assertTrue(TestesApoio.integrante(copia, bruno).getFuncoes().contains(funcao));
        assertTrue(copia.temPapel(bruno.getId(), Papel.GERENTE));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void nomeEhAparadoAntesDeSalvar() throws Exception {
        mvc.perform(post("/projetos/" + original.getId() + "/duplicar").with(csrf()).param("nome", "   Aparado   "))
                .andExpect(status().is3xxRedirection());
        assertEquals("Aparado", copiaDe(ana).getNome());
    }
}

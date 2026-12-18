package br.edu.aesa.sgc.edital;

import br.edu.aesa.sgc.catalogo.OpcaoRepository;
import br.edu.aesa.sgc.catalogo.TipoOpcao;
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
import java.util.Set;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Situação da inscrição no edital, próximo marco com alerta e kits de documentos de habilitação. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AcompanhamentoEditalWebTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired EditalRepository editais;
    @Autowired OpcaoRepository opcoes;
    @Autowired Clock relogio;

    Usuario ana, bruno;
    Projeto projeto;
    Edital edital;
    LocalDate hoje;

    @BeforeEach
    void preparar() {
        hoje = LocalDate.now(relogio);
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
        bruno = usuarios.save(new Usuario("Bruno", "bruno@teste.com", "hash"));
        Projeto p = new Projeto("Festival", null, null);
        p.adicionarPessoa(ana, Papel.CRIADOR);
        p.adicionarPessoa(bruno, Papel.COLABORADOR);
        projeto = projetos.saveAndFlush(p);
        edital = editais.save(new Edital(projeto, "Funcultura Música", "Fundarpe", hoje.plusDays(5), null, List.of("RG")));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void editalNovoComecaComoInteresse() throws Exception {
        assertEquals(StatusInscricao.INTERESSE, editais.findById(edital.getId()).orElseThrow().getStatus());
        mvc.perform(get(edital.getEndereco()))
                .andExpect(content().string(containsString("Preparando inscrição")));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void marcoForaDaListaVemDeOutra() throws Exception {
        mvc.perform(post("/editais/" + edital.getId() + "/acompanhar").with(csrf())
                        .param("status", "INSCRITO").param("proximaEtapa", "OUTRA").param("proximaEtapaOutra", "Visita técnica")
                        .param("proximaData", hoje.plusDays(3).toString()))
                .andExpect(flash().attributeExists("msg"));
        assertEquals("Visita técnica", editais.findById(edital.getId()).orElseThrow().getProximaEtapa());
        mvc.perform(get(edital.getEndereco()))
                .andExpect(content().string(containsString("<option value=\"OUTRA\" selected=\"selected\">")))
                .andExpect(content().string(containsString("value=\"Visita técnica\"")));

        mvc.perform(post("/editais/" + edital.getId() + "/acompanhar").with(csrf())
                        .param("status", "INSCRITO").param("proximaEtapa", "OUTRA").param("proximaEtapaOutra", " ")
                        .param("proximaData", hoje.plusDays(3).toString()))
                .andExpect(flash().attribute("erro", "Escreva qual é o próximo marco."));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void gestorMudaSituacaoEMarcoERegistraNoHistorico() throws Exception {
        mvc.perform(post("/editais/" + edital.getId() + "/acompanhar").with(csrf())
                        .param("status", "INSCRITO").param("proximaEtapa", "Resultado preliminar")
                        .param("proximaData", hoje.plusDays(3).toString()))
                .andExpect(redirectedUrl(edital.getEndereco()))
                .andExpect(flash().attributeExists("msg"));
        Edital e = editais.findById(edital.getId()).orElseThrow();
        assertEquals(StatusInscricao.INSCRITO, e.getStatus());
        assertEquals("Resultado preliminar", e.getProximaEtapa());

        mvc.perform(get("/projetos/" + projeto.getId() + "/historico")).andExpect(content().string(containsString("para Inscrito")));
        mvc.perform(get("/projetos/" + projeto.getId() + "/editais"))
                .andExpect(content().string(containsString("Resultado preliminar")));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void marcoSemDataEhRecusado() throws Exception {
        mvc.perform(post("/editais/" + edital.getId() + "/acompanhar").with(csrf())
                        .param("status", "INSCRITO").param("proximaEtapa", "Resultado"))
                .andExpect(flash().attributeExists("erro"));
        assertEquals(StatusInscricao.INTERESSE, editais.findById(edital.getId()).orElseThrow().getStatus());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void colaboradorNaoMudaASituacao() throws Exception {
        mvc.perform(post("/editais/" + edital.getId() + "/acompanhar").with(csrf()).param("status", "CONTEMPLADO"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void depoisDeInscritoOPrazoDeInscricaoParaDeAlertarEOMarcoPassaAAlertar() throws Exception {
        mvc.perform(get("/")).andExpect(content().string(containsString("Inscrições do edital Funcultura Música")));

        mvc.perform(post("/editais/" + edital.getId() + "/acompanhar").with(csrf())
                .param("status", "INSCRITO").param("proximaEtapa", "Resultado preliminar")
                .param("proximaData", hoje.plusDays(2).toString()));
        mvc.perform(get("/"))
                .andExpect(content().string(not(containsString("Inscrições do edital Funcultura Música"))))
                .andExpect(content().string(containsString("Resultado preliminar do edital Funcultura Música (Festival) é em 2 dias")));
    }

    @Test
    void naoContempladoNaoAvancaNoTrilho() {
        assertEquals(StatusInscricao.INSCRITO.nivel(), StatusInscricao.NAO_CONTEMPLADO.nivel());
        assertTrue(StatusInscricao.CONTEMPLADO.nivel() > StatusInscricao.NAO_CONTEMPLADO.nivel());
        assertFalse(StatusInscricao.SUPLENTE.noTrilho());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void formularioMostraOsKitsECadaDocumentoDoKitEhUmaCategoriaPadrao() throws Exception {
        mvc.perform(get("/projetos/" + projeto.getId() + "/editais/novo"))
                .andExpect(content().string(containsString("Usar uma lista pronta de documentos de habilitação")))
                .andExpect(content().string(containsString("Certificado MEI (CCMEI)")));

        Set<String> categorias = new java.util.HashSet<>();
        opcoes.visiveis(TipoOpcao.CATEGORIA_DOC, Set.of(-1L)).forEach(o -> categorias.add(o.getNome()));
        for (KitsHabilitacao.Kit kit : KitsHabilitacao.KITS) {
            for (String doc : kit.documentos()) {
                assertTrue(categorias.contains(doc), "falta a categoria padrão: " + doc);
            }
        }
    }
}

package br.edu.aesa.sgc.editalpe;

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

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Catálogo de editais de PE: sincronização com fonte falsa, filtros, salvar, levar para projeto e alertas. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class EditaisPeWebTest {

    @Autowired MockMvc mvc;
    @Autowired EditaisPeService service;
    @Autowired EditalPublicoRepository editais;
    @Autowired EditalSalvoRepository salvos;
    @Autowired SincronizacaoRepository sincronizacoes;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired Clock relogio;

    Usuario ana;
    Projeto projeto;
    FonteFalsa fonte;
    LocalDateTime agora;

    /** Fonte em memória: devolve o que o teste mandar, ou falha se pedido. */
    static class FonteFalsa implements FonteEditais {
        List<EditalImportado> itens = new ArrayList<>();
        boolean falhar;

        @Override public String codigo() { return "TESTE"; }
        @Override public String nome() { return "Fonte de teste"; }
        @Override public List<EditalImportado> buscar(LocalDate desde) {
            if (falhar) {
                throw new IllegalStateException("fora do ar");
            }
            return itens;
        }
    }

    EditalImportado edital(String id, String titulo, String orgao, LocalDateTime ate, BigDecimal valor, String... areas) {
        return new EditalImportado("TESTE", id, titulo, orgao, "Descrição de " + titulo, List.of(areas), "Edital",
                List.of("Pessoa Física", "MEI"), agora.minusDays(5), ate, false, valor, 5, "https://exemplo.gov.br/" + id);
    }

    @BeforeEach
    void preparar() {
        agora = LocalDateTime.now(relogio);
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
        Projeto p = new Projeto("Festival", null, null);
        p.adicionarPessoa(ana, Papel.CRIADOR);
        projeto = projetos.saveAndFlush(p);

        fonte = new FonteFalsa();
        fonte.itens.add(edital("1", "Edital PNAB de Música", "Prefeitura Municipal de Caruaru", agora.plusDays(3), new BigDecimal("8000"), "Música"));
        fonte.itens.add(edital("2", "Funcultura Audiovisual 2026", "Fundarpe", agora.plusDays(40), new BigDecimal("150000"), "Audiovisual"));
        fonte.itens.add(edital("3", "Prêmio de Teatro", "Secretaria de Cultura do Estado de Pernambuco", agora.minusDays(10), null, "Teatro"));
        fonte.itens.add(new EditalImportado("TESTE", "4", "Mostra futura", "Fundarpe", null, List.of("Dança"), "Festival",
                List.of(), agora.plusDays(10), agora.plusDays(30), false, null, null, null));
        service.sincronizar(fonte);
    }

    private EditalPublico porId(String idExterno) {
        return editais.findByFonteAndIdExterno("TESTE", idExterno).orElseThrow();
    }

    @Test
    void sincronizarCriaEClassificaERegistra() {
        assertEquals(4, editais.findByFonte("TESTE").size());
        EditalPublico pnab = porId("1");
        assertEquals("PNAB", pnab.getMecanismo());
        assertEquals("Caruaru", pnab.getMunicipio());
        assertEquals("Funcultura", porId("2").getMecanismo());
        Sincronizacao s = sincronizacoes.findFirstByFonteOrderByQuandoDesc("TESTE").orElseThrow();
        assertTrue(s.isSucesso());
        assertEquals(4, s.getNovos());
    }

    @Test
    void sincronizarDeNovoAtualizaSemDuplicarEDesativaOQueSumiu() {
        fonte.itens.set(1, edital("2", "Funcultura Audiovisual 2026 (retificado)", "Fundarpe", agora.plusDays(45), null, "Audiovisual"));
        fonte.itens.remove(0); // o edital 1 sumiu da fonte
        Sincronizacao s = service.sincronizar(fonte);
        assertEquals(0, s.getNovos());
        assertEquals(4, editais.findByFonte("TESTE").size());
        assertEquals("Funcultura Audiovisual 2026 (retificado)", porId("2").getTitulo());
        assertFalse(porId("1").isAtivo());
    }

    @Test
    void falhaNaFonteFicaRegistradaENaoApagaNada() {
        fonte.falhar = true;
        Sincronizacao s = service.sincronizar(fonte);
        assertFalse(s.isSucesso());
        assertTrue(s.getMensagem().contains("fora do ar"));
        assertTrue(porId("1").isAtivo());
    }

    @Test
    void situacoesSaoCalculadasPeloRelogio() {
        assertEquals(SituacaoEdital.ENCERRANDO, porId("1").situacao(agora));
        assertEquals(SituacaoEdital.ABERTA, porId("2").situacao(agora));
        assertEquals(SituacaoEdital.ENCERRADA, porId("3").situacao(agora));
        assertEquals(SituacaoEdital.FUTURA, porId("4").situacao(agora));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void listaPadraoMostraSoAbertosOrdenadosPeloPrazo() throws Exception {
        String html = mvc.perform(get("/editais-pe"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Edital PNAB de Música")))
                .andExpect(content().string(containsString("Funcultura Audiovisual 2026")))
                .andExpect(content().string(not(containsString("Prêmio de Teatro"))))
                .andExpect(content().string(not(containsString("Mostra futura"))))
                .andReturn().getResponse().getContentAsString();
        assertTrue(html.indexOf("Edital PNAB de Música") < html.indexOf("Funcultura Audiovisual 2026"));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void filtrosDeSituacaoTextoAreaMecanismoMunicipioEValor() throws Exception {
        mvc.perform(get("/editais-pe").param("situacao", "ENCERRADAS"))
                .andExpect(content().string(containsString("Prêmio de Teatro")))
                .andExpect(content().string(not(containsString("Edital PNAB de Música"))));
        mvc.perform(get("/editais-pe").param("situacao", "FUTURAS"))
                .andExpect(content().string(containsString("Mostra futura")));
        mvc.perform(get("/editais-pe").param("q", "audiovisual fundarpe"))
                .andExpect(content().string(containsString("Funcultura Audiovisual")))
                .andExpect(content().string(not(containsString("Edital PNAB de Música"))));
        mvc.perform(get("/editais-pe").param("q", "musica"))   // sem acento também acha
                .andExpect(content().string(containsString("Edital PNAB de Música")));
        mvc.perform(get("/editais-pe").param("area", "Audiovisual"))
                .andExpect(content().string(not(containsString("Edital PNAB de Música"))));
        mvc.perform(get("/editais-pe").param("mecanismo", "PNAB"))
                .andExpect(content().string(not(containsString("Funcultura Audiovisual"))));
        mvc.perform(get("/editais-pe").param("municipio", "Caruaru"))
                .andExpect(content().string(containsString("Edital PNAB de Música")))
                .andExpect(content().string(not(containsString("Funcultura Audiovisual"))));
        mvc.perform(get("/editais-pe").param("valor", "ACIMA_200K"))
                .andExpect(content().string(containsString("Nenhum edital com esses filtros")));
        mvc.perform(get("/editais-pe").param("valor", "DE_50K_A_200K"))
                .andExpect(content().string(containsString("Funcultura Audiovisual")));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void parametrosEstranhosNaoQuebramAPagina() throws Exception {
        mvc.perform(get("/editais-pe").param("pagina", "-5").param("situacao", "").param("ordem", "VALOR"))
                .andExpect(status().isOk());
        mvc.perform(get("/editais-pe").param("pagina", "999")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void salvarEDessalvarEFiltroDeSalvos() throws Exception {
        Long id = porId("2").getId();
        mvc.perform(post("/editais-pe/" + id + "/salvar").with(csrf()).param("voltar", "/editais-pe?situacao=TODAS"))
                .andExpect(redirectedUrl("/editais-pe?situacao=TODAS"));
        assertTrue(salvos.findByUsuarioIdAndEditalId(ana.getId(), id).isPresent());

        mvc.perform(get("/editais-pe").param("salvos", "true"))
                .andExpect(content().string(containsString("Funcultura Audiovisual")))
                .andExpect(content().string(not(containsString("Edital PNAB de Música"))));

        mvc.perform(post("/editais-pe/" + id + "/salvar").with(csrf()).header("X-SGC-Script", "1"))
                .andExpect(content().string("removido"));
        assertTrue(salvos.findByUsuarioIdAndEditalId(ana.getId(), id).isEmpty());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void voltarParaForaDoSistemaEhIgnorado() throws Exception {
        Long id = porId("2").getId();
        mvc.perform(post("/editais-pe/" + id + "/salvar").with(csrf()).param("voltar", "https://malicioso.example"))
                .andExpect(redirectedUrl("/editais-pe/" + id));
        mvc.perform(post("/editais-pe/" + id + "/salvar").with(csrf()).param("voltar", "/editais-pe//malicioso.example"))
                .andExpect(redirectedUrl("/editais-pe/" + id));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void detalheMostraFatosEProjetosParaLevar() throws Exception {
        mvc.perform(get("/editais-pe/" + porId("2").getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("R$ 150.000")))
                .andExpect(content().string(containsString("Pessoa Física, MEI")))
                .andExpect(content().string(containsString("Festival")))   // projeto da Ana para levar
                .andExpect(content().string(containsString("https://exemplo.gov.br/2")));
        mvc.perform(get("/editais-pe/999999")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void levarParaProjetoAbreOFormularioPreenchido() throws Exception {
        Long id = porId("2").getId();
        mvc.perform(post("/editais-pe/" + id + "/projeto").with(csrf()).param("projetoId", projeto.getId().toString()))
                .andExpect(redirectedUrl("/projetos/" + projeto.getId() + "/editais/novo?origem=" + id));
        mvc.perform(get("/projetos/" + projeto.getId() + "/editais/novo").param("origem", id.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"Funcultura Audiovisual 2026\"")))
                .andExpect(content().string(containsString("value=\"Fundarpe\"")))
                .andExpect(content().string(containsString("Dados trazidos do")));
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void naoLevaParaProjetoDeOutraPessoa() throws Exception {
        usuarios.save(new Usuario("Bruno", "bruno@teste.com", "hash"));
        Long id = porId("2").getId();
        mvc.perform(post("/editais-pe/" + id + "/projeto").with(csrf()).param("projetoId", projeto.getId().toString()))
                .andExpect(redirectedUrl("/editais-pe/" + id))
                .andExpect(flash().attributeExists("erro"));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void editalSalvoPertoDoFimViraAlertaEHomeMostraAbertos() throws Exception {
        mvc.perform(post("/editais-pe/" + porId("1").getId() + "/salvar").with(csrf()));
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Edital PE")))
                .andExpect(content().string(containsString("Inscrições de Edital PNAB de Música terminam em 3 dias")))
                .andExpect(content().string(containsString("Editais abertos em PE")));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void menuTemOLinkDosEditais() throws Exception {
        mvc.perform(get("/projetos")).andExpect(content().string(Matchers.containsString("Editais PE")));
    }
}

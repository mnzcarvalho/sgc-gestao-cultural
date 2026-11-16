package br.edu.aesa.sgc.projeto;

import br.edu.aesa.sgc.TestesApoio;
import br.edu.aesa.sgc.catalogo.OpcaoRepository;
import br.edu.aesa.sgc.documento.Documento;
import br.edu.aesa.sgc.documento.DocumentoRepository;
import br.edu.aesa.sgc.edital.Edital;
import br.edu.aesa.sgc.edital.EditalRepository;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Home e lista de projetos: vazio, ordem alfabética e alertas misturados. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class HomeWebTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired EditalRepository editais;
    @Autowired DocumentoRepository documentos;
    @Autowired OpcaoRepository opcoes;

    Usuario ana;

    @BeforeEach
    void preparar() {
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
    }

    private Projeto projeto(String nome, LocalDate prazo) {
        Projeto p = new Projeto(nome, null, prazo);
        p.adicionarPessoa(ana, Papel.CRIADOR);
        return projetos.saveAndFlush(p);
    }

    @Test
    @WithMockUser("ana@teste.com")
    void usuarioNovoVeAHomeVaziaComMensagem() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("nenhum projeto")))
                .andExpect(content().string(Matchers.containsString("Nenhum prazo ou documento")));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void paginaDeProjetosVaziaMostraMensagem() throws Exception {
        mvc.perform(get("/projetos"))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("nenhum projeto")));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void homeListaProjetosEmOrdemAlfabeticaSemDiferenciarMaiusculas() throws Exception {
        projeto("zeta projeto", null);
        projeto("Alfa projeto", null);
        projeto("mango projeto", null);
        projeto("Beta projeto", null);

        String html = mvc.perform(get("/")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertOrdem(html, "Alfa projeto", "Beta projeto", "mango projeto", "zeta projeto");
        assertFalse(html.contains("nenhum projeto"));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void paginaDeProjetosTambemOrdenaSemDiferenciarMaiusculas() throws Exception {
        projeto("zeta projeto", null);
        projeto("Alfa projeto", null);
        projeto("mango projeto", null);

        String html = mvc.perform(get("/projetos")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertOrdem(html, "Alfa projeto", "mango projeto", "zeta projeto");
    }

    @Test
    @WithMockUser("ana@teste.com")
    void homeNaoMostraProjetosDeOutrasPessoas() throws Exception {
        Usuario bruno = usuarios.save(new Usuario("Bruno", "bruno@teste.com", "hash"));
        Projeto alheio = new Projeto("Projeto secreto do Bruno", null, null);
        alheio.adicionarPessoa(bruno, Papel.CRIADOR);
        projetos.saveAndFlush(alheio);
        projeto("Meu projeto", null);

        mvc.perform(get("/"))
                .andExpect(content().string(Matchers.containsString("Meu projeto")))
                .andExpect(content().string(Matchers.not(Matchers.containsString("Projeto secreto do Bruno"))));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void homeComAlertasMisturadosNaoLancaErro() throws Exception {
        LocalDate hoje = LocalDate.now();
        Projeto p = projeto("Com alertas", hoje.plusDays(3));
        projeto("Prazo vencido", hoje.minusDays(2));
        editais.saveAndFlush(new Edital(p, "Edital quase", null, hoje.plusDays(2), null, List.of("RG")));
        editais.saveAndFlush(new Edital(p, "Edital sem nada", null, hoje.plusDays(200), null, List.of()));
        var rg = TestesApoio.categoria(opcoes, "RG");
        var eu = TestesApoio.integrante(p, ana);
        documentos.saveAndFlush(new Documento(p, eu, rg, "vencido.pdf", "a-" + System.nanoTime() + ".pdf",
                "application/pdf", 1, hoje.minusDays(10), LocalDateTime.now()));
        documentos.saveAndFlush(new Documento(p, eu, rg, "vencendo.pdf", "b-" + System.nanoTime() + ".pdf",
                "application/pdf", 1, hoje.plusDays(5), LocalDateTime.now()));
        documentos.saveAndFlush(new Documento(p, eu, rg, "sem-validade.pdf", "c-" + System.nanoTime() + ".pdf",
                "application/pdf", 1, null, LocalDateTime.now()));

        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Edital quase")))
                .andExpect(content().string(Matchers.containsString("Prazo final do projeto Com alertas")))
                .andExpect(content().string(Matchers.not(Matchers.containsString("Nenhum prazo ou documento"))));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void homeComProjetoSemPrazoNemDescricaoFunciona() throws Exception {
        projeto("Simples", null);
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(content().string(Matchers.containsString("Simples")));
        mvc.perform(get("/projetos")).andExpect(status().isOk()).andExpect(content().string(Matchers.containsString("Simples")));
    }

    private static void assertOrdem(String html, String... nomes) {
        int anterior = -1;
        for (String nome : nomes) {
            int pos = html.indexOf(nome);
            assertTrue(pos >= 0, "não encontrou " + nome);
            assertTrue(pos > anterior, nome + " fora de ordem");
            anterior = pos;
        }
    }
}

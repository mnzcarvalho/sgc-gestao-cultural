package br.edu.aesa.sgc.historico;

import br.edu.aesa.sgc.projeto.Papel;
import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.projeto.ProjetoRepository;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Histórico visto projeto a projeto, com assunto, e projetos arquivados. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class HistoricoPorProjetoWebTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired HistoricoService historico;
    @Autowired EntityManager em;

    Usuario ana, bruno;
    Projeto festival, sarau;

    @BeforeEach
    void preparar() {
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
        bruno = usuarios.save(new Usuario("Bruno", "bruno@teste.com", "hash"));
        festival = new Projeto("Festival", null, null);
        festival.adicionarPessoa(ana, Papel.CRIADOR);
        festival.adicionarPessoa(bruno, Papel.COLABORADOR);
        festival = projetos.saveAndFlush(festival);
        sarau = new Projeto("Sarau", null, null);
        sarau.adicionarPessoa(ana, Papel.CRIADOR);
        sarau = projetos.saveAndFlush(sarau);
    }

    private HistoricoService.DoProjeto h(Projeto p, String assunto) throws Exception {
        var pedido = get("/projetos/" + p.getId() + "/historico");
        if (assunto != null) {
            pedido.param("assunto", assunto);
        }
        return (HistoricoService.DoProjeto) mvc.perform(pedido).andExpect(status().isOk())
                .andReturn().getModelAndView().getModel().get("h");
    }

    private List<String> textos(HistoricoService.DoProjeto h) {
        return h.dias().stream().flatMap(d -> d.eventos().stream()).map(Evento::getDescricao).toList();
    }

    @Test
    void assuntoEDeduzidoDoTextoDaAcao() {
        assertEquals(Assunto.DOCUMENTO, Assunto.deduzir("enviou o documento \"RG\" de Zé"));
        assertEquals(Assunto.TAREFA, Assunto.deduzir("criou a tarefa \"Ligar para o documento\""));
        assertEquals(Assunto.EQUIPE, Assunto.deduzir("adicionou Eva como GERENTE"));
        assertEquals(Assunto.EQUIPE, Assunto.deduzir("tirou Zé da equipe"));
        assertEquals(Assunto.ORCAMENTO, Assunto.deduzir("tirou \"Som\" do orçamento"));
        assertEquals(Assunto.EDITAL, Assunto.deduzir("mudou o edital \"Funcultura\" para Inscrito"));
        assertEquals(Assunto.PROJETO, Assunto.deduzir("duplicou o projeto como \"Festival 2\""));
        assertEquals(Assunto.PROJETO, Assunto.deduzir("arquivou o projeto"));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void cadaProjetoTemOSeuHistoricoEOFiltroPorAssunto() throws Exception {
        historico.registrar(festival, "ana@teste.com", "enviou o documento \"RG\" de Ana", false);
        historico.registrar(festival, "ana@teste.com", "criou a tarefa \"Som\"", false);
        historico.registrar(sarau, "ana@teste.com", "criou a tarefa \"Cadeiras\"", false);

        var tudo = h(festival, null);
        assertEquals(2, tudo.total());
        assertFalse(textos(tudo).stream().anyMatch(t -> t.contains("Cadeiras")), "não mistura com outro projeto");
        assertEquals(1L, tudo.porAssunto().get(Assunto.DOCUMENTO));

        var docs = h(festival, "DOCUMENTO");
        assertEquals(List.of("Ana enviou o documento \"RG\" de Ana"), textos(docs));

        mvc.perform(get("/historico"))
                .andExpect(content().string(containsString("/projetos/" + festival.getId() + "/historico")))
                .andExpect(content().string(containsString("/projetos/" + sarau.getId() + "/historico")));
    }

    @Test
    void colaboradorNaoVeRegistrosRestritosNoHistoricoDoProjeto() throws Exception {
        historico.registrar(festival, "ana@teste.com", "enviou o documento \"RG\" de Ana", true);
        historico.registrar(festival, "ana@teste.com", "criou a tarefa \"Som\"", false);

        mvc.perform(get("/projetos/" + festival.getId() + "/historico").with(user("bruno@teste.com")))
                .andExpect(content().string(containsString("criou a tarefa")))
                .andExpect(content().string(not(containsString("RG"))));
        mvc.perform(get("/projetos/" + sarau.getId() + "/historico").with(user("bruno@teste.com")))
                .andExpect(status().isNotFound());
    }

    @Autowired br.edu.aesa.sgc.projeto.ArquivamentoRepository arquivamentos;

    private List<?> modelo(String url, String chave, String quem) throws Exception {
        return (List<?>) mvc.perform(get(url).with(user(quem))).andReturn().getModelAndView().getModel().get(chave);
    }

    @Test
    void arquivarESoParaQuemArquivou() throws Exception {
        // a lixeira no canto de cada projeto da lista arquiva; dentro do projeto não há mais o botão
        mvc.perform(get("/projetos").with(user("ana@teste.com")))
                .andExpect(content().string(containsString("/projetos/" + festival.getId() + "/arquivar")));
        mvc.perform(get("/projetos/" + festival.getId()).with(user("ana@teste.com")))
                .andExpect(content().string(not(containsString("/arquivar"))));
        mvc.perform(post("/projetos/" + festival.getId() + "/arquivar").with(csrf()).with(user("ana@teste.com")))
                .andExpect(redirectedUrl("/projetos#arquivados"));
        mvc.perform(get("/projetos").with(user("ana@teste.com")))
                .andExpect(content().string(containsString("/projetos/" + festival.getId() + "/desarquivar?voltar=lista")));
        em.flush();
        em.clear();

        // para a Ana: saiu da lista e da Home e foi para os arquivados
        assertEquals(1, modelo("/projetos", "projetos", "ana@teste.com").size());
        assertEquals(1, modelo("/projetos", "arquivados", "ana@teste.com").size());
        assertEquals(1, modelo("/", "projetos", "ana@teste.com").size());
        // para o Bruno, da mesma equipe, nada mudou
        assertEquals(1, modelo("/projetos", "projetos", "bruno@teste.com").size());
        assertTrue(modelo("/projetos", "arquivados", "bruno@teste.com").isEmpty());

        // continua consultável, com a faixa só para a Ana
        mvc.perform(get("/projetos/" + festival.getId()).with(user("ana@teste.com")))
                .andExpect(content().string(containsString("Você arquivou este projeto em")));
        mvc.perform(get("/projetos/" + festival.getId()).with(user("bruno@teste.com")))
                .andExpect(content().string(not(containsString("Você arquivou este projeto em"))));
    }

    @Test
    void cadaParticipanteArquivaEDesarquivaParaSi() throws Exception {
        mvc.perform(post("/projetos/" + festival.getId() + "/arquivar").with(csrf()).with(user("bruno@teste.com")));
        mvc.perform(post("/projetos/" + festival.getId() + "/arquivar").with(csrf()).with(user("ana@teste.com")));
        mvc.perform(post("/projetos/" + festival.getId() + "/arquivar").with(csrf()).with(user("ana@teste.com"))); // repetir não duplica
        em.flush();
        em.clear();
        assertEquals(2, arquivamentos.count());

        mvc.perform(post("/projetos/" + festival.getId() + "/desarquivar").with(csrf()).with(user("ana@teste.com")));
        em.flush();
        em.clear();
        assertEquals(1, modelo("/projetos", "arquivados", "bruno@teste.com").size(), "o Bruno continua com ele arquivado");
        assertTrue(arquivamentos.findByProjetoIdAndUsuarioId(festival.getId(), ana.getId()).isEmpty());
        assertEquals(2, modelo("/projetos", "projetos", "ana@teste.com").size());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void secaoDeArquivadosApareceMesmoVazia() throws Exception {
        mvc.perform(get("/projetos")).andExpect(content().string(containsString("Nenhum projeto arquivado")));
        mvc.perform(get("/historico")).andExpect(content().string(containsString("Nenhum projeto arquivado")));
    }

    @Test
    void quemNaoParticipaNaoArquiva() throws Exception {
        usuarios.save(new Usuario("Eva", "eva@teste.com", "hash"));
        mvc.perform(post("/projetos/" + sarau.getId() + "/arquivar").with(csrf()).with(user("eva@teste.com")))
                .andExpect(status().isNotFound());
    }
}

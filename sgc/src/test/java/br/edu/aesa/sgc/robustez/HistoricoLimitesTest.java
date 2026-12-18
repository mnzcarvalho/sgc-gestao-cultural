package br.edu.aesa.sgc.robustez;

import br.edu.aesa.sgc.historico.Evento;
import br.edu.aesa.sgc.historico.EventoRepository;
import br.edu.aesa.sgc.historico.HistoricoService;
import br.edu.aesa.sgc.historico.Visibilidade;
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

import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Limites e visibilidade do histórico: 100 eventos por página, descrição de 400 caracteres, AUTOR e GESTORES. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class HistoricoLimitesTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired EventoRepository eventos;
    @Autowired HistoricoService historico;

    Usuario ana, bruno, carla, davi;
    Projeto projeto;
    LocalDateTime base = LocalDateTime.of(2026, 1, 1, 12, 0);

    @BeforeEach
    void preparar() {
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
        bruno = usuarios.save(new Usuario("Bruno", "bruno@teste.com", "hash"));
        carla = usuarios.save(new Usuario("Carla", "carla@teste.com", "hash"));
        davi = usuarios.save(new Usuario("Davi", "davi@teste.com", "hash"));
        projeto = new Projeto("Festival", null, null);
        projeto.adicionarPessoa(ana, Papel.CRIADOR);
        projeto.adicionarPessoa(bruno, Papel.GERENTE);
        projeto.adicionarPessoa(carla, Papel.COLABORADOR);
        projeto.adicionarPessoa(davi, Papel.COLABORADOR);
        projeto = projetos.saveAndFlush(projeto);
    }

    private Evento evento(Usuario autor, String descricao, int minutos, Visibilidade v) {
        return eventos.saveAndFlush(new Evento(projeto, autor, descricao, base.plusMinutes(minutos), v));
    }

    private List<String> descricoesVistasPor(String email) {
        return historico.recentes(email).stream().map(Evento::getDescricao).toList();
    }

    @Test
    void com101EventosSoOs100MaisRecentesAparecemComOMaisNovoPrimeiro() {
        for (int i = 0; i < 101; i++) {
            evento(ana, "evento " + i, i, Visibilidade.TODOS);
        }

        List<String> vistos = descricoesVistasPor("ana@teste.com");

        assertEquals(100, vistos.size());
        assertEquals("evento 100", vistos.get(0));
        assertEquals("evento 1", vistos.get(99));
        assertFalse(vistos.contains("evento 0"));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void historicoDoProjetoMostra50PorVezEMostrarMaisTrazOutros50() throws Exception {
        for (int i = 0; i < 101; i++) {
            evento(ana, "evento " + i, i, Visibilidade.TODOS);
        }
        String url = "/projetos/" + projeto.getId() + "/historico";

        var h = (HistoricoService.DoProjeto) mvc.perform(get(url)).andExpect(status().isOk())
                .andReturn().getModelAndView().getModel().get("h");
        assertEquals(50, h.mostrando());
        assertTrue(h.temMais());
        var mais = (HistoricoService.DoProjeto) mvc.perform(get(url).param("quantos", "100"))
                .andReturn().getModelAndView().getModel().get("h");
        assertEquals(100, mais.mostrando());
        assertEquals(101, mais.filtrados());
    }

    @Test
    void eventosComOMesmoMomentoSaoOrdenadosPeloMaisNovoPrimeiro() {
        evento(ana, "primeiro", 5, Visibilidade.TODOS);
        evento(ana, "segundo", 5, Visibilidade.TODOS);

        assertEquals(List.of("segundo", "primeiro"), descricoesVistasPor("ana@teste.com"));
    }

    @Test
    void descricaoAcimaDe400CaracteresEhTruncadaEGravadaSemErro() {
        String longa = "y".repeat(500);

        historico.registrar(projeto, "ana@teste.com", longa, false);
        eventos.flush();

        Evento gravado = eventos.findAll().get(0);
        assertEquals(400, gravado.getDescricao().length());
        assertTrue(gravado.getDescricao().startsWith("Ana yyy"));
    }

    @Test
    void descricaoDeExatamente400CaracteresNaoEhAlterada() {
        String exata = "z".repeat(400);
        Evento e = evento(ana, exata, 0, Visibilidade.TODOS);
        assertEquals(exata, e.getDescricao());
    }

    @Test
    void eventoDeVisibilidadeAutorSoApareceParaOAutor() {
        evento(carla, "agenda particular da Carla", 1, Visibilidade.AUTOR);

        assertTrue(descricoesVistasPor("carla@teste.com").contains("agenda particular da Carla"));
        assertFalse(descricoesVistasPor("ana@teste.com").contains("agenda particular da Carla"));   // nem o criador
        assertFalse(descricoesVistasPor("bruno@teste.com").contains("agenda particular da Carla"));  // nem o gerente
        assertFalse(descricoesVistasPor("davi@teste.com").contains("agenda particular da Carla"));
    }

    @Test
    void eventoDeGestoresApareceParaCriadorEGerenteMasNaoParaColaborador() {
        evento(carla, "documento da Carla", 1, Visibilidade.GESTORES);

        assertTrue(descricoesVistasPor("ana@teste.com").contains("documento da Carla"));
        assertTrue(descricoesVistasPor("bruno@teste.com").contains("documento da Carla"));
        assertTrue(descricoesVistasPor("carla@teste.com").contains("documento da Carla"));    // o próprio autor
        assertFalse(descricoesVistasPor("davi@teste.com").contains("documento da Carla"));    // outro colaborador
    }

    @Test
    void eventoDeTodosApareceParaAEquipeInteira() {
        evento(ana, "reuniao marcada", 1, Visibilidade.TODOS);

        for (String email : List.of("ana@teste.com", "bruno@teste.com", "carla@teste.com", "davi@teste.com")) {
            assertTrue(descricoesVistasPor(email).contains("reuniao marcada"), email);
        }
    }

    @Test
    void pessoaDeForaNaoVeNada() {
        usuarios.save(new Usuario("Eva", "eva@teste.com", "hash"));
        evento(ana, "segredo", 1, Visibilidade.TODOS);

        assertTrue(historico.recentes("eva@teste.com").isEmpty());
    }

    @Test
    void registrarDentroDeTransacaoGravaOEvento() {
        historico.registrar(projeto, "ana@teste.com", "fez algo", Visibilidade.AUTOR);
        historico.registrar(projeto, "ana@teste.com", "fez outra coisa", true);

        var todos = eventos.findAll();
        assertEquals(2, todos.size());
        assertTrue(todos.stream().anyMatch(e -> e.getVisibilidade() == Visibilidade.AUTOR));
        assertTrue(todos.stream().anyMatch(e -> e.getVisibilidade() == Visibilidade.GESTORES));
    }
}

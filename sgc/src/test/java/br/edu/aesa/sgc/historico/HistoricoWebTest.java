package br.edu.aesa.sgc.historico;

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

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Histórico: o que é registrado e quem pode ver. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class HistoricoWebTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired EventoRepository eventos;
    @Autowired HistoricoService historico;
    @Autowired br.edu.aesa.sgc.catalogo.OpcaoRepository opcoes;

    Usuario ana, carla, eva;
    Projeto projeto;

    @BeforeEach
    void preparar() {
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
        carla = usuarios.save(new Usuario("Carla", "carla@teste.com", "hash"));
        eva = usuarios.save(new Usuario("Eva", "eva@teste.com", "hash"));
        projeto = new Projeto("Festival", null, null);
        projeto.adicionarPessoa(ana, Papel.CRIADOR);
        projeto.adicionarPessoa(carla, Papel.COLABORADOR);
        projeto = projetos.saveAndFlush(projeto);
    }

    private String doProjeto() {
        return "/projetos/" + projeto.getId() + "/historico";
    }

    private List<String> descricoes() {
        return eventos.findAll().stream().map(Evento::getDescricao).toList();
    }

    @Test
    @WithMockUser("ana@teste.com")
    void criarEEditarProjetoEAdicionarPessoaViramEventos() throws Exception {
        mvc.perform(post("/projetos").with(csrf()).param("nome", "Novo Projeto"));
        mvc.perform(post("/projetos/" + projeto.getId()).with(csrf()).param("nome", "Festival 2"));
        mvc.perform(post("/projetos/" + projeto.getId() + "/equipe").with(csrf())
                .param("email", "eva@teste.com").param("papel", "GERENTE"));

        var textos = descricoes();
        assertTrue(textos.contains("Ana criou o projeto"));
        assertTrue(textos.contains("Ana editou as informações do projeto"));
        assertTrue(textos.contains("Ana adicionou Eva como Gestor"));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void acaoQueFalhaNaoGeraEvento() throws Exception {
        mvc.perform(post("/projetos/" + projeto.getId() + "/equipe").with(csrf())
                .param("email", "ninguem@teste.com").param("papel", "GERENTE"));
        assertTrue(eventos.findAll().isEmpty());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void paginaMostraOsEventosDosMeusProjetos() throws Exception {
        historico.registrar(projeto, "ana@teste.com", "fez algo importante", false);

        mvc.perform(get(doProjeto()))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Ana fez algo importante")));
    }

    @Test
    @WithMockUser("eva@teste.com")
    void quemNaoParticipaNaoVeOHistoricoDoProjeto() throws Exception {
        historico.registrar(projeto, "ana@teste.com", "segredo do projeto", false);

        mvc.perform(get("/historico"))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.not(Matchers.containsString("Festival"))));
        mvc.perform(get(doProjeto())).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser("carla@teste.com")
    void colaboradorNaoVeEventosDeDocumentosDeOutros() throws Exception {
        historico.registrar(projeto, "ana@teste.com", "enviou documento restrito da Ana", true);
        historico.registrar(projeto, "carla@teste.com", "enviou documento restrito da Carla", true);
        historico.registrar(projeto, "ana@teste.com", "fez algo publico", false);

        mvc.perform(get(doProjeto()))
                .andExpect(content().string(Matchers.allOf(
                        Matchers.containsString("fez algo publico"),
                        Matchers.containsString("documento restrito da Carla"),
                        Matchers.not(Matchers.containsString("documento restrito da Ana")))));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void criadorVeEventosRestritosDeTodos() throws Exception {
        historico.registrar(projeto, "carla@teste.com", "enviou documento restrito da Carla", true);

        mvc.perform(get(doProjeto()))
                .andExpect(content().string(Matchers.containsString("documento restrito da Carla")));
    }

    @Test
    @WithMockUser("carla@teste.com")
    void envioDeDocumentoGeraEventoRestrito() throws Exception {
        mvc.perform(multipart("/projetos/" + projeto.getId() + "/documentos")
                .file(new MockMultipartFile("arquivo", "rg.pdf", "application/pdf", "x".getBytes()))
                .param("categoriaId", br.edu.aesa.sgc.TestesApoio.categoria(opcoes, "RG").getId().toString()).with(csrf()));

        var evento = eventos.findAll().get(0);
        assertEquals("Carla enviou o documento \"RG\" de Carla", evento.getDescricao());
        assertTrue(evento.isRestrito());
    }
}

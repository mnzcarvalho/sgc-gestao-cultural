package br.edu.aesa.sgc.tarefa;

import br.edu.aesa.sgc.contato.Contato;
import br.edu.aesa.sgc.contato.ContatoRepository;
import br.edu.aesa.sgc.projeto.*;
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

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Quadro de tarefas: criar, mover (arrastar e botões), editar, excluir, progresso e permissões. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TarefaWebTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired TarefaRepository tarefas;
    @Autowired ContatoRepository contatos;
    @Autowired TarefaService service;

    Usuario ana, bruno, carla;
    Projeto projeto;

    @BeforeEach
    void preparar() {
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
        bruno = usuarios.save(new Usuario("Bruno", "bruno@teste.com", "hash"));
        carla = usuarios.save(new Usuario("Carla", "carla@teste.com", "hash"));
        projeto = new Projeto("Festival", null, null);
        projeto.adicionarPessoa(ana, Papel.CRIADOR);
        projeto.adicionarPessoa(bruno, Papel.COLABORADOR);
        projeto = projetos.saveAndFlush(projeto);
    }

    private void criar(String titulo, String status) throws Exception {
        mvc.perform(post("/projetos/" + projeto.getId() + "/tarefas").with(csrf())
                        .param("titulo", titulo).param("status", status))
                .andExpect(redirectedUrl("/projetos/" + projeto.getId() + "/tarefas"))
                .andExpect(flash().attributeExists("msg"));
    }

    private List<String> coluna(StatusTarefa status) {
        return tarefas.findByProjetoIdAndStatusOrderByPosicaoAscIdAsc(projeto.getId(), status).stream()
                .map(Tarefa::getTitulo).toList();
    }

    private Tarefa tarefa(String titulo) {
        return tarefas.doProjeto(projeto.getId()).stream().filter(t -> t.getTitulo().equals(titulo)).findFirst().orElseThrow();
    }

    @Test
    @WithMockUser("ana@teste.com")
    void criaTarefasNoFimDaColunaEMostraNoQuadro() throws Exception {
        criar("Orçamento", "A_FAZER");
        criar("Pauta para imprensa", "A_FAZER");
        assertEquals(List.of("Orçamento", "Pauta para imprensa"), coluna(StatusTarefa.A_FAZER));

        mvc.perform(get("/projetos/" + projeto.getId() + "/tarefas"))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Pauta para imprensa")))
                .andExpect(content().string(Matchers.containsString("0 de 2 tarefas feitas")));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void tituloVazioEhRecusado() throws Exception {
        mvc.perform(post("/projetos/" + projeto.getId() + "/tarefas").with(csrf()).param("titulo", "   "))
                .andExpect(flash().attributeExists("erro"));
        assertTrue(tarefas.doProjeto(projeto.getId()).isEmpty());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void arrastarMudaColunaEPosicaoERenumeraAsDuasColunas() throws Exception {
        criar("A", "A_FAZER");
        criar("B", "A_FAZER");
        criar("C", "A_FAZER");
        criar("X", "FAZENDO");

        mvc.perform(post("/tarefas/" + tarefa("B").getId() + "/mover").with(csrf())
                        .header("X-SGC-Script", "1").param("status", "FAZENDO").param("posicao", "0"))
                .andExpect(status().isNoContent());

        assertEquals(List.of("A", "C"), coluna(StatusTarefa.A_FAZER));
        assertEquals(List.of("B", "X"), coluna(StatusTarefa.FAZENDO));
        assertEquals(0, tarefa("A").getPosicao());
        assertEquals(1, tarefa("C").getPosicao());

        // reordenar dentro da mesma coluna
        mvc.perform(post("/tarefas/" + tarefa("A").getId() + "/mover").with(csrf())
                        .header("X-SGC-Script", "1").param("status", "A_FAZER").param("posicao", "5"))
                .andExpect(status().isNoContent());
        assertEquals(List.of("C", "A"), coluna(StatusTarefa.A_FAZER));
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void outrosNaoMovemNemEditamTarefas() throws Exception {
        service.criar(projeto.getId(), new TarefaService.Form("Som e luz", null, null, null, StatusTarefa.A_FAZER), "ana@teste.com");
        Long id = tarefa("Som e luz").getId();
        mvc.perform(post("/tarefas/" + id + "/mover").with(csrf()).param("status", "FEITO"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/tarefas/" + id + "/editar")).andExpect(status().isForbidden());
        mvc.perform(post("/tarefas/" + id + "/excluir").with(csrf())).andExpect(status().isForbidden());
        assertEquals(StatusTarefa.A_FAZER, tarefa("Som e luz").getStatus());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void sairDeFeitoApagaADataDeConclusaoEProgressoContaAsFeitas() throws Exception {
        criar("Um", "FEITO");
        criar("Dois", "A_FAZER");
        criar("Tres", "A_FAZER");
        criar("Quatro", "FEITO");

        TarefaService.Progresso p = service.progressos(List.of(projeto.getId())).get(projeto.getId());
        assertEquals(2, p.feitas());
        assertEquals(4, p.total());
        assertEquals(50, p.percentual());

        mvc.perform(post("/tarefas/" + tarefa("Um").getId() + "/mover").with(csrf())
                .header("X-SGC-Script", "1").param("status", "FAZENDO"));
        assertNull(tarefa("Um").getConcluidaEm());
        assertEquals(25, service.progressos(List.of(projeto.getId())).get(projeto.getId()).percentual());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void projetoSemTarefasTemProgressoZero() {
        TarefaService.Progresso p = service.progressos(List.of(projeto.getId())).get(projeto.getId());
        assertEquals(0, p.total());
        assertEquals(0, p.percentual());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void moverSemColunaPeloScriptDevolve422() throws Exception {
        criar("Sem destino", "A_FAZER");
        mvc.perform(post("/tarefas/" + tarefa("Sem destino").getId() + "/mover").with(csrf())
                        .header("X-SGC-Script", "1"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @WithMockUser("carla@teste.com")
    void quemNaoParticipaNaoVeNemMove() throws Exception {
        Tarefa t = tarefas.save(new Tarefa(projeto, ana, "Segredo", null, null, null, StatusTarefa.A_FAZER, 0,
                java.time.LocalDateTime.now()));
        mvc.perform(get("/projetos/" + projeto.getId() + "/tarefas")).andExpect(status().isNotFound());
        mvc.perform(post("/tarefas/" + t.getId() + "/mover").with(csrf()).header("X-SGC-Script", "1")
                .param("status", "FEITO")).andExpect(status().isNotFound());
        mvc.perform(post("/projetos/" + projeto.getId() + "/tarefas").with(csrf()).param("titulo", "Invasão"))
                .andExpect(status().isNotFound());
        assertEquals(StatusTarefa.A_FAZER, tarefas.findById(t.getId()).orElseThrow().getStatus());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void colaboradorNaoEditaNemExcluiTarefaDeOutraPessoa() throws Exception {
        Tarefa t = tarefas.save(new Tarefa(projeto, ana, "Da Ana", null, null, null, StatusTarefa.A_FAZER, 0,
                java.time.LocalDateTime.now()));
        mvc.perform(get("/tarefas/" + t.getId() + "/editar")).andExpect(status().isForbidden());
        mvc.perform(post("/tarefas/" + t.getId()).with(csrf()).param("titulo", "Mudei")).andExpect(status().isForbidden());
        mvc.perform(post("/tarefas/" + t.getId() + "/excluir").with(csrf())).andExpect(status().isForbidden());
        assertEquals("Da Ana", tarefas.findById(t.getId()).orElseThrow().getTitulo());
    }

    @Test
    @WithMockUser("carla@teste.com")
    void gerenteTambemMontaOQuadro() throws Exception {
        projeto.adicionarPessoa(carla, Papel.GERENTE);
        projetos.saveAndFlush(projeto);
        mvc.perform(post("/projetos/" + projeto.getId() + "/tarefas").with(csrf()).param("titulo", "Da gerente"))
                .andExpect(redirectedUrl("/projetos/" + projeto.getId() + "/tarefas"));
        Long id = tarefa("Da gerente").getId();
        mvc.perform(post("/tarefas/" + id + "/mover").with(csrf()).param("status", "FEITO"))
                .andExpect(redirectedUrl("/projetos/" + projeto.getId() + "/tarefas"));
        assertEquals(StatusTarefa.FEITO, tarefa("Da gerente").getStatus());
        mvc.perform(get("/tarefas/" + id + "/editar")).andExpect(status().isOk());
        mvc.perform(get("/projetos/" + projeto.getId() + "/tarefas"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Nova tarefa")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("data-quadro=\"sim\"")));   // arrastar ligado
        mvc.perform(post("/tarefas/" + id + "/excluir").with(csrf())).andExpect(status().is3xxRedirection());
        assertTrue(tarefas.doProjeto(projeto.getId()).isEmpty());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void colaboradorNaoCriaTarefas() throws Exception {
        mvc.perform(post("/projetos/" + projeto.getId() + "/tarefas").with(csrf()).param("titulo", "Minha"))
                .andExpect(status().isForbidden());
        assertTrue(tarefas.doProjeto(projeto.getId()).isEmpty());
        mvc.perform(get("/projetos/" + projeto.getId() + "/tarefas"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Nova tarefa"))))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("aqui você acompanha")))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("data-quadro"))));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void responsavelDeOutroProjetoEhRecusado() throws Exception {
        Projeto outro = new Projeto("Outro", null, null);
        outro.adicionarPessoa(carla, Papel.CRIADOR);
        outro = projetos.saveAndFlush(outro);
        Long deFora = outro.integranteDoUsuario(carla.getId()).orElseThrow().getId();
        mvc.perform(post("/projetos/" + projeto.getId() + "/tarefas").with(csrf())
                        .param("titulo", "X").param("responsavelId", deFora.toString()))
                .andExpect(flash().attributeExists("erro"));
        assertTrue(tarefas.doProjeto(projeto.getId()).isEmpty());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void excluirRenumeraAColuna() throws Exception {
        criar("A", "A_FAZER");
        criar("B", "A_FAZER");
        criar("C", "A_FAZER");
        mvc.perform(post("/tarefas/" + tarefa("A").getId() + "/excluir").with(csrf()))
                .andExpect(redirectedUrl("/projetos/" + projeto.getId() + "/tarefas"));
        assertEquals(List.of("B", "C"), coluna(StatusTarefa.A_FAZER));
        assertEquals(0, tarefa("B").getPosicao());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void tirarPessoaDaAgendaDaEquipeSoltaAsTarefasDela() throws Exception {
        Contato ze = contatos.save(new Contato(ana, "Zé", null, null, null));
        mvc.perform(post("/projetos/" + projeto.getId() + "/equipe/agenda").with(csrf()).param("contatoId", ze.getId().toString()));
        Long zeIntegrante = projetos.findVisivel(projeto.getId(), ana.getId()).orElseThrow().getIntegrantes().stream()
                .filter(i -> i.getContato() != null).findFirst().orElseThrow().getId();
        mvc.perform(post("/projetos/" + projeto.getId() + "/tarefas").with(csrf())
                .param("titulo", "Filmar").param("responsavelId", zeIntegrante.toString()));
        assertNotNull(tarefa("Filmar").getResponsavel());

        mvc.perform(post("/projetos/" + projeto.getId() + "/integrantes/" + zeIntegrante + "/remover").with(csrf()))
                .andExpect(flash().attributeExists("msg"));
        tarefas.flush();
        assertNull(tarefas.findById(tarefa("Filmar").getId()).orElseThrow().getResponsavel());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void contatoDaAgendaDeOutraPessoaNaoApareceComoResponsavel() throws Exception {
        Contato ze = contatos.save(new Contato(ana, "Zé Particular", null, null, null));
        Projeto p = projetos.findVisivel(projeto.getId(), ana.getId()).orElseThrow();
        p.adicionarContato(ze);
        projetos.saveAndFlush(p);
        Integrante i = projetos.findVisivel(projeto.getId(), ana.getId()).orElseThrow().getIntegrantes().stream()
                .filter(x -> x.getContato() != null).findFirst().orElseThrow();
        tarefas.save(new Tarefa(p, ana, "Filmar", null, i, null, StatusTarefa.A_FAZER, 0, java.time.LocalDateTime.now()));

        mvc.perform(get("/projetos/" + projeto.getId() + "/tarefas"))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.not(Matchers.containsString("Zé Particular"))))
                .andExpect(content().string(Matchers.containsString("Pessoa da agenda de outra pessoa")));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void projetoEHomeMostramOProgresso() throws Exception {
        criar("Feita", "FEITO");
        criar("Aberta", "A_FAZER");
        mvc.perform(get("/projetos/" + projeto.getId()))
                .andExpect(content().string(Matchers.containsString("1 de 2 tarefas feitas")));
        mvc.perform(get("/"))
                .andExpect(content().string(Matchers.containsString("50% · 1 em aberto")));
    }
}

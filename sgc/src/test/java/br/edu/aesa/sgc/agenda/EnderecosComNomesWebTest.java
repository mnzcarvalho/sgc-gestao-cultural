package br.edu.aesa.sgc.agenda;

import br.edu.aesa.sgc.catalogo.Opcao;
import br.edu.aesa.sgc.edital.Edital;
import br.edu.aesa.sgc.edital.EditalRepository;
import br.edu.aesa.sgc.projeto.Integrante;
import br.edu.aesa.sgc.projeto.Papel;
import br.edu.aesa.sgc.projeto.Projeto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Endereços com o nome do projeto e do edital, editais dentro do projeto, documentos por pessoa e catálogo com lápis e ×. */
@TestPropertySource(properties = "sgc.enderecos.com-nomes=true")
class EnderecosComNomesWebTest extends BaseAgenda {

    @Autowired EditalRepository editais;
    @Autowired br.edu.aesa.sgc.tarefa.TarefaRepository tarefas;

    private Edital edital(Projeto p, String nome) {
        return editais.saveAndFlush(new Edital(p, nome, "Funcultura", LocalDate.of(2027, 3, 1),
                "https://exemplo.gov.br/edital", List.of("RG")));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void linksERedirecionamentosUsamONome() throws Exception {
        Edital e = edital(projeto, "Funcultura Música 2026");
        mvc.perform(get("/projetos/" + projeto.getId() + "/editais"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/projetos/festival/editais/funcultura-musica-2026\"")))
                .andExpect(content().string(containsString("href=\"/projetos/festival/equipe\"")));
        mvc.perform(get("/editais/" + e.getId()))
                .andExpect(redirectedUrl("/projetos/festival/editais/funcultura-musica-2026"));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void enderecoComNomeAbreAPagina() throws Exception {
        edital(projeto, "Funcultura Música 2026");
        mvc.perform(get("/projetos/festival")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Festival")));
        mvc.perform(get("/projetos/festival/tarefas")).andExpect(status().isOk());
        mvc.perform(get("/projetos/festival/editais/funcultura-musica-2026")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Funcultura Música 2026")));
        mvc.perform(get("/projetos/" + projeto.getId())).andExpect(status().isOk());   // número continua valendo
        mvc.perform(get("/projetos/nao-existe")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser("eva@teste.com")
    void nomeNaoAbrePortaParaQuemNaoParticipa() throws Exception {
        mvc.perform(get("/projetos/festival")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void nomesIguaisGanhamONumeroNoFim() throws Exception {
        Projeto outro = new Projeto("Festival", null, null);
        outro.adicionarPessoa(ana, Papel.CRIADOR);
        outro = projetos.saveAndFlush(outro);
        mvc.perform(get("/projetos"))
                .andExpect(content().string(containsString("href=\"/projetos/festival-" + projeto.getId() + "\"")))
                .andExpect(content().string(containsString("href=\"/projetos/festival-" + outro.getId() + "\"")));
        mvc.perform(get("/projetos/festival-" + outro.getId())).andExpect(status().isOk());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void postPeloEnderecoComNome() throws Exception {
        mvc.perform(post("/projetos/festival/equipe/agenda").with(csrf()).param("contatoId", contato(ana, "Zé").getId().toString()))
                .andExpect(redirectedUrl("/projetos/festival/equipe"));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void editalDeOutroProjetoPeloEnderecoDoMeuDa404() throws Exception {
        Projeto outro = new Projeto("Outro", null, null);
        outro.adicionarPessoa(ana, Papel.CRIADOR);
        outro = projetos.saveAndFlush(outro);
        Edital doOutro = edital(outro, "Edital X");
        mvc.perform(get("/projetos/" + projeto.getId() + "/editais/" + doOutro.getId())).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void documentosAgrupadosPorPessoaComLapisEX() throws Exception {
        Opcao rg = categoriaPropria(ana, "RG");
        Integrante daCarla = recarregar().integranteDoUsuario(carla.getId()).orElseThrow();
        documentoDe(projeto, daCarla, rg, "rg-carla.pdf");
        limparCache();
        mvc.perform(get("/projetos/" + projeto.getId() + "/documentos"))
                .andExpect(content().string(containsString("class=\"tabela docs-tabela\"")))
                .andExpect(content().string(stringContainsInOrder("docs-pessoa", "Carla", "1 documento", "RG", "rg-carla.pdf", "botao-lapis", "botao-x")));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void pessoasEPerfisDoProjetoPeloNome() throws Exception {
        naEquipe(recarregar(), contato(ana, "Seu Biu do Pífe"));
        limparCache();
        mvc.perform(get("/projetos/" + projeto.getId() + "/equipe"))
                .andExpect(content().string(containsString("href=\"/projetos/festival/pessoas/carla\"")))
                .andExpect(content().string(containsString("href=\"/projetos/festival/perfis/seu-biu-do-pife\"")));
        mvc.perform(get("/projetos/festival/pessoas/carla")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Carla")));
        mvc.perform(get("/projetos/festival/perfis/seu-biu-do-pife")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Seu Biu do Pífe")));
        mvc.perform(get("/projetos/festival/pessoas/" + carla.getId())).andExpect(status().isOk());   // número continua valendo
        mvc.perform(get("/projetos/festival/pessoas/eva")).andExpect(status().is4xxClientError());    // fora da equipe
    }

    @Test
    @WithMockUser("ana@teste.com")
    void perfilDaAgendaPeloNome() throws Exception {
        var ze = contato(ana, "Zé da Rabeca");
        contato(eva, "Zé da Rabeca");   // o mesmo nome na agenda de outra pessoa não atrapalha
        mvc.perform(get("/pessoas"))
                .andExpect(content().string(containsString("href=\"/pessoas/perfil/ze-da-rabeca\"")));
        mvc.perform(get("/pessoas/perfil/ze-da-rabeca")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Zé da Rabeca")));
        mvc.perform(get("/pessoas/perfil/" + ze.getId())).andExpect(status().isOk());
        mvc.perform(post("/pessoas/perfil/ze-da-rabeca/documentos/999999/excluir").with(csrf()))
                .andExpect(status().isNotFound());   // o nome vira número e cai nas regras de sempre
    }

    @Test
    @WithMockUser("eva@teste.com")
    void perfilDeOutraPessoaPeloNomeNaoAbre() throws Exception {
        contato(ana, "Zé da Rabeca");
        mvc.perform(get("/pessoas/perfil/ze-da-rabeca")).andExpect(status().is4xxClientError());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void documentoPelaCategoriaEPessoa() throws Exception {
        var rg = categoriaPropria(ana, "RG");
        Integrante daCarla = recarregar().integranteDoUsuario(carla.getId()).orElseThrow();
        var velho = documentoDe(projeto, daCarla, rg, "rg-2025.pdf");
        var novo = documentoDe(projeto, daCarla, rg, "rg-2026.pdf");
        limparCache();
        mvc.perform(get("/projetos/" + projeto.getId() + "/documentos"))
                .andExpect(content().string(containsString("href=\"/documentos/rg-carla/editar\"")))
                .andExpect(content().string(containsString("href=\"/documentos/rg-carla-" + velho.getId() + "/editar\"")));
        mvc.perform(get("/documentos/rg-carla/editar")).andExpect(status().isOk())
                .andExpect(content().string(containsString("rg-2026.pdf")));
        mvc.perform(get("/documentos/" + novo.getId() + "/editar")).andExpect(status().isOk());
        mvc.perform(get("/documentos/nao-existe/editar")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser("eva@teste.com")
    void documentoPeloNomeNaoAbreParaQuemEstaFora() throws Exception {
        documentoDe(projeto, recarregar().integranteDoUsuario(carla.getId()).orElseThrow(), categoriaPropria(ana, "RG"), "rg.pdf");
        limparCache();
        mvc.perform(get("/documentos/rg-carla/editar")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void tarefaPeloTitulo() throws Exception {
        var t = tarefas.saveAndFlush(new br.edu.aesa.sgc.tarefa.Tarefa(projeto, ana, "Montar o palco", null, null, null,
                br.edu.aesa.sgc.tarefa.StatusTarefa.values()[0], 0, java.time.LocalDateTime.now()));
        mvc.perform(get("/projetos/" + projeto.getId() + "/tarefas"))
                .andExpect(content().string(containsString("href=\"/tarefas/montar-o-palco/editar\"")));
        mvc.perform(get("/tarefas/montar-o-palco/editar")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Montar o palco")));
        mvc.perform(get("/tarefas/" + t.getId() + "/editar")).andExpect(status().isOk());
        mvc.perform(get("/tarefas/nao-existe/editar")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void categoriasSoComLapisEX() throws Exception {
        categoriaPropria(ana, "Certidão");
        mvc.perform(get("/pessoas"))
                .andExpect(content().string(containsString("Renomear Certidão")))
                .andExpect(content().string(containsString("Apagar Certidão")))
                .andExpect(content().string(not(containsString("em uso"))))
                .andExpect(content().string(containsString("+ Nova categoria")));
    }
}

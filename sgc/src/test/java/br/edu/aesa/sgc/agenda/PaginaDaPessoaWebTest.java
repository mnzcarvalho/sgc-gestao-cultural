package br.edu.aesa.sgc.agenda;

import br.edu.aesa.sgc.catalogo.Opcao;
import br.edu.aesa.sgc.contato.Contato;
import br.edu.aesa.sgc.projeto.Integrante;
import br.edu.aesa.sgc.projeto.Papel;
import br.edu.aesa.sgc.projeto.Participacao;
import br.edu.aesa.sgc.projeto.PessoaService.Ficha;
import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.projeto.SaidaEquipeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;

import java.time.LocalDate;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Página de cada pessoa: documentos editáveis e projetos de agora e de antes. */
class PaginaDaPessoaWebTest extends BaseAgenda {

    @Autowired SaidaEquipeRepository saidas;

    private Ficha ficha(String endereco) throws Exception {
        return (Ficha) mvc.perform(get(endereco)).andExpect(status().isOk())
                .andReturn().getModelAndView().getModel().get("ficha");
    }

    private Projeto projetoDaAna(String nome, LocalDate prazoFinal) {
        Projeto p = new Projeto(nome, null, prazoFinal);
        p.adicionarPessoa(ana, Papel.CRIADOR);
        return projetos.saveAndFlush(p);
    }

    @Test
    @WithMockUser("ana@teste.com")
    void pessoaDaAgendaMostraProjetosDeAgoraEDeAntes() throws Exception {
        Contato ze = contato(ana, "Zé");
        naEquipe(projeto, ze);                                                       // em andamento
        naEquipe(projetoDaAna("Sarau 2025", LocalDate.now().minusDays(10)), ze);     // prazo já passou
        Projeto mostra = projetoDaAna("Mostra", null);
        Integrante naMostra = naEquipe(mostra, ze);
        limparCache();

        // tirado da equipe pela tela: fica registrado como "saiu"
        mvc.perform(post("/projetos/" + mostra.getId() + "/integrantes/" + naMostra.getId() + "/remover").with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertEquals(1, saidas.doContato(ze.getId()).size());

        Ficha f = ficha("/pessoas/perfil/" + ze.getId());
        assertEquals(1, f.atuais().size());
        assertEquals(2, f.anteriores().size());
        mvc.perform(get("/pessoas/perfil/" + ze.getId()))
                .andExpect(content().string(containsString("Festival")))
                .andExpect(content().string(containsString("Projeto concluído")))
                .andExpect(content().string(containsString("Saiu da equipe")));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void quemVoltouParaAEquipeNaoApareceComoSaiu() throws Exception {
        Contato ze = contato(ana, "Zé");
        Integrante i = naEquipe(projeto, ze);
        limparCache();
        mvc.perform(post("/projetos/" + projeto.getId() + "/integrantes/" + i.getId() + "/remover").with(csrf()));
        naEquipe(projetos.findById(projeto.getId()).orElseThrow(), contatos.findById(ze.getId()).orElseThrow());
        limparCache();

        Ficha f = ficha("/pessoas/perfil/" + ze.getId());
        assertEquals(1, f.atuais().size());
        assertTrue(f.anteriores().isEmpty());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void listaDePessoasLevaParaAPaginaEResumeProjetosEDocumentos() throws Exception {
        Contato ze = contato(ana, "Zé");
        Opcao rg = categoriaPropria(ana, "RG");
        var doc = documentoDe(projeto, naEquipe(projeto, ze), rg, "rg.pdf");
        doc.alterar(rg, LocalDate.now().minusDays(1));   // vencido
        limparCache();

        mvc.perform(get("/pessoas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/pessoas/perfil/" + ze.getId())))
                .andExpect(content().string(containsString("1 agora")))
                .andExpect(content().string(containsString("1 vencido")))
                .andExpect(content().string(not(containsString("/pessoas/colegas/"))));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void apagarPessoaQueJaSaiuDeUmProjetoFunciona() throws Exception {
        Contato ze = contato(ana, "Zé");
        Integrante i = naEquipe(projeto, ze);
        limparCache();
        mvc.perform(post("/projetos/" + projeto.getId() + "/integrantes/" + i.getId() + "/remover").with(csrf()));

        mvc.perform(post("/contatos/" + ze.getId() + "/excluir").with(csrf()))
                .andExpect(redirectedUrl("/pessoas"))
                .andExpect(flash().attributeExists("msg"));
        assertEquals(0, saidas.doContato(ze.getId()).size());
    }

    // ---------- pessoas com login: página dentro do projeto ----------

    private String naEquipeDe(Long usuarioId) {
        return "/projetos/" + projeto.getId() + "/pessoas/" + usuarioId;
    }

    @Test
    @WithMockUser("ana@teste.com")
    void gestorAbreAPessoaDentroDoProjetoEPodeEnviar() throws Exception {
        limparCache();
        mvc.perform(get(naEquipeDe(bruno.getId())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(projeto.getNome())))
                .andExpect(content().string(containsString("Bruno")))
                .andExpect(content().string(containsString(">Gestor<")))
                .andExpect(content().string(containsString("Enviar documento neste projeto")))
                .andExpect(content().string(containsString("name=\"retorno\"")));
        mvc.perform(get("/projetos/" + projeto.getId()))
                .andExpect(content().string(containsString("href=\"" + naEquipeDe(bruno.getId()) + "\"")));
    }

    @Test
    @WithMockUser("carla@teste.com")
    void colaboradoraNaoAbreNemVeLinkNosNomes() throws Exception {
        limparCache();
        mvc.perform(get(naEquipeDe(bruno.getId()))).andExpect(status().isForbidden());
        mvc.perform(get("/projetos/" + projeto.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("/projetos/" + projeto.getId() + "/pessoas/"))));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void pessoaQuePerdeuOAcessoAbreComAviso() throws Exception {
        Long participacaoDaCarla = projeto.getParticipacoes().stream()
                .filter(p -> p.getUsuario().getId().equals(carla.getId()))
                .map(Participacao::getId).findFirst().orElseThrow();
        limparCache();
        mvc.perform(post("/projetos/" + projeto.getId() + "/equipe/" + participacaoDaCarla + "/remover").with(csrf()))
                .andExpect(status().is3xxRedirection());

        mvc.perform(get(naEquipeDe(carla.getId())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("sem acesso ao projeto")));
    }

    @Test
    @WithMockUser("eva@teste.com")
    void quemNaoEstaNoProjetoNaoAbre() throws Exception {
        mvc.perform(get(naEquipeDe(bruno.getId()))).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void pessoaForaDaEquipeEEnderecoAntigoNaoExistem() throws Exception {
        mvc.perform(get(naEquipeDe(999999L))).andExpect(status().isNotFound());
        mvc.perform(get("/pessoas/colegas/" + bruno.getId())).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void editarDocumentoPelaPaginaDaPessoaVoltaParaEla() throws Exception {
        Opcao rg = categoriaPropria(ana, "RG");
        Opcao cv = categoriaPropria(ana, "Currículo");
        var doc = documentoDe(projeto, projeto.integranteDoUsuario(bruno.getId()).orElseThrow(), rg, "rg-bruno.pdf");
        limparCache();

        mvc.perform(post("/documentos/" + doc.getId()).with(csrf()).param("colega", bruno.getId().toString())
                        .param("categoriaId", cv.getId().toString()))
                .andExpect(redirectedUrl(naEquipeDe(bruno.getId()) + "#documentos"));
        assertEquals("Currículo", documentos.findById(doc.getId()).orElseThrow().getTipo());
    }

    @org.junit.jupiter.api.Test
    @org.springframework.security.test.context.support.WithMockUser("ana@teste.com")
    void documentosDaPessoaSoAbremAEdicaoPeloLapis() throws Exception {
        var rg = categoriaPropria(ana, "RG");
        var d = documentoDe(projeto, recarregar().integranteDoUsuario(carla.getId()).orElseThrow(), rg, "rg-carla.pdf");
        limparCache();
        mvc.perform(get("/projetos/" + projeto.getId() + "/pessoas/" + carla.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(stringContainsInOrder("doc-lapis", "data-alterna=\"doc-editar-" + d.getId() + "\"",
                        "rg-carla.pdf", "id=\"doc-editar-" + d.getId() + "\" hidden")));
    }
}

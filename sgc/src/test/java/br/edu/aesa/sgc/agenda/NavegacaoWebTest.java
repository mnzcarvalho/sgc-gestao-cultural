package br.edu.aesa.sgc.agenda;

import br.edu.aesa.sgc.catalogo.TipoOpcao;
import br.edu.aesa.sgc.contato.Contato;
import br.edu.aesa.sgc.projeto.Integrante;
import org.junit.jupiter.api.Test;
import org.springframework.security.test.context.support.WithMockUser;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Navegação dentro do projeto: abas, caminho no topo, pessoas sem sair do projeto e "volta de onde veio". */
class NavegacaoWebTest extends BaseAgenda {

    private String base() {
        return "/projetos/" + projeto.getId();
    }

    @Test
    @WithMockUser("carla@teste.com")
    void todaPaginaDoProjetoTemAsAbasEOCaminho() throws Exception {
        for (String pagina : new String[]{"", "/equipe", "/ficha-tecnica", "/tarefas", "/documentos", "/orcamento", "/editais", "/historico"}) {
            mvc.perform(get(base() + pagina))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("class=\"abas-projeto\"")))
                    .andExpect(content().string(containsString("aria-label=\"Caminho\"")));
        }
        mvc.perform(get(base() + "/tarefas"))
                .andExpect(content().string(containsString("href=\"" + base() + "\">Festival</a>")))
                .andExpect(content().string(stringContainsInOrder("abas", "ativa", "Tarefas")))
                .andExpect(content().string(not(containsString("Voltar ao projeto"))))
                .andExpect(content().string(not(containsString("mais-projeto"))));   // colaboradora não edita nem duplica
    }

    @Test
    @WithMockUser("ana@teste.com")
    void criadorTemEditarEDuplicarNoMenuDasAbas() throws Exception {
        mvc.perform(get(base()))
                .andExpect(content().string(containsString("mais-projeto")))
                .andExpect(content().string(containsString("href=\"" + base() + "/editar\"")))
                .andExpect(content().string(containsString("href=\"" + base() + "/duplicar\"")));
    }

    @Test
    @WithMockUser("eva@teste.com")
    void foraDoProjetoNaoHaAbas() throws Exception {
        mvc.perform(get("/projetos")).andExpect(content().string(not(containsString("class=\"abas-projeto\""))));
        mvc.perform(get(base())).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void perfilDaAgendaAbreDentroDoProjeto() throws Exception {
        Contato ze = contato(bruno, "Zé do Pife");
        naEquipe(projeto, ze);
        limparCache();
        mvc.perform(get(base() + "/perfis/" + ze.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Zé do Pife")))
                .andExpect(content().string(containsString("Abrir perfil completo")))
                .andExpect(content().string(containsString("class=\"abas-projeto\"")));
        mvc.perform(get(base() + "/equipe"))
                .andExpect(content().string(containsString("href=\"" + base() + "/perfis/" + ze.getId() + "\"")));
    }

    @Test
    @WithMockUser("carla@teste.com")
    void colaboradorNaoAbrePerfilNoProjeto() throws Exception {
        Contato ze = contato(ana, "Zé");
        naEquipe(projeto, ze);
        limparCache();
        mvc.perform(get(base() + "/perfis/" + ze.getId())).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void perfilDaAgendaDeOutroGestorNaoAbre() throws Exception {
        Contato daAna = contato(ana, "Zé da Ana");
        naEquipe(projeto, daAna);
        limparCache();
        mvc.perform(get(base() + "/perfis/" + daAna.getId())).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void criarFuncaoNaBuscaJaDaAFuncaoParaAPessoa() throws Exception {
        Integrante daCarla = recarregar().integranteDoUsuario(carla.getId()).orElseThrow();
        limparCache();
        mvc.perform(post(base() + "/integrantes/" + daCarla.getId() + "/funcoes/nova").with(csrf())
                        .param("novaFuncao", "Iluminadora"))
                .andExpect(redirectedUrl(base() + "/equipe"));
        limparCache();
        Integrante depois = recarregar().integranteDoUsuario(carla.getId()).orElseThrow();
        assertTrue(depois.getFuncoes().stream().anyMatch(f -> f.getNome().equals("Iluminadora")));
        assertTrue(opcoes.findAll().stream().anyMatch(o -> o.getNome().equals("Iluminadora") && o.getTipo() == TipoOpcao.FUNCAO));
    }

    @Test
    @WithMockUser("carla@teste.com")
    void colaboradorNaoCriaFuncaoNaPessoa() throws Exception {
        Integrante doBruno = recarregar().integranteDoUsuario(bruno.getId()).orElseThrow();
        limparCache();
        mvc.perform(post(base() + "/integrantes/" + doBruno.getId() + "/funcoes/nova").with(csrf())
                        .param("novaFuncao", "Intrusa"))
                .andExpect(status().isForbidden());
        assertTrue(opcoes.findAll().stream().noneMatch(o -> o.getNome().equals("Intrusa")));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void categoriaCriadaNosDocumentosVoltaParaOsDocumentos() throws Exception {
        mvc.perform(post("/catalogo").with(csrf()).param("tipo", "CATEGORIA_DOC").param("nome", "Certidão")
                        .param("retorno", base() + "/documentos"))
                .andExpect(redirectedUrl(base() + "/documentos"));
        mvc.perform(get(base() + "/documentos")).andExpect(content().string(containsString("Criar categoria")));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void retornoParaOutroSiteEIgnorado() throws Exception {
        for (String ruim : new String[]{"https://golpe.com", "//golpe.com", "/\\golpe.com", "javascript:alert(1)"}) {
            mvc.perform(post("/catalogo").with(csrf()).param("tipo", "FUNCAO").param("nome", "F" + ruim.length())
                            .param("retorno", ruim))
                    .andExpect(redirectedUrl("/pessoas"));
        }
    }

    @Test
    @WithMockUser("ana@teste.com")
    void formularioDeEdicaoLembraDeOndeAPessoaVeio() throws Exception {
        Contato ze = contato(ana, "Zé");
        limparCache();
        mvc.perform(get("/contatos/" + ze.getId() + "/editar").header("Referer", "http://localhost" + base() + "/equipe"))
                .andExpect(content().string(containsString("name=\"retorno\" value=\"" + base() + "/equipe\"")))
                .andExpect(content().string(containsString("href=\"" + base() + "/equipe\">Cancelar")));
        mvc.perform(get("/contatos/" + ze.getId() + "/editar").header("Referer", "https://outro-site.com/x"))
                .andExpect(content().string(not(containsString("name=\"retorno\""))));
    }
}

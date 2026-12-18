package br.edu.aesa.sgc.agenda;

import br.edu.aesa.sgc.catalogo.Opcao;
import br.edu.aesa.sgc.contato.Contato;
import br.edu.aesa.sgc.documento.Documento;
import br.edu.aesa.sgc.documento.DocumentoPessoal;
import br.edu.aesa.sgc.documento.DocumentoPessoalRepository;
import br.edu.aesa.sgc.projeto.Integrante;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;

import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Perfil: documentos gerais enviados uma vez e escolhidos, por caixa, para cada projeto. */
class PerfilDocumentosWebTest extends BaseAgenda {

    @Autowired DocumentoPessoalRepository pessoais;

    private DocumentoPessoal enviarGeral(Contato c, Opcao categoria, String arquivo) throws Exception {
        mvc.perform(multipart("/pessoas/perfil/" + c.getId() + "/documentos")
                        .file(new MockMultipartFile("arquivo", arquivo, "application/pdf", "%PDF-1.4 teste".getBytes()))
                        .param("categoriaId", categoria.getId().toString()).with(csrf()))
                .andExpect(redirectedUrl("/pessoas/perfil/" + c.getId() + "#documentos"))
                .andExpect(flash().attributeExists("msg"));
        return pessoais.findByContatoIdAndExcluidoEmIsNullOrderByEnviadoEmDesc(c.getId()).getFirst();
    }

    private void salvarCaixas(Contato c, Long projetoId, Long... docs) throws Exception {
        var pedido = post("/pessoas/perfil/" + c.getId() + "/projetos/" + projetoId).with(csrf());
        for (Long d : docs) {
            pedido.param("documentos", d.toString());
        }
        mvc.perform(pedido).andExpect(redirectedUrl("/pessoas/perfil/" + c.getId() + "#projeto-" + projetoId));
        limparCache();
    }

    private List<Documento> noProjeto(Integrante i) {
        return documentos.findByDonoIdOrderByEnviadoEmDesc(i.getId());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void documentoGeralApareceNoPerfilEAbreNaAba() throws Exception {
        Contato ze = contato(ana, "Zé");
        DocumentoPessoal rg = enviarGeral(ze, categoriaPropria(ana, "RG"), "rg-ze.pdf");

        mvc.perform(get("/pessoas/perfil/" + ze.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("rg-ze.pdf")))
                .andExpect(content().string(containsString("Visualizar")));
        mvc.perform(get("/pessoas/perfil/documentos/" + rg.getId() + "/arquivo"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", startsWith("inline")))
                .andExpect(content().contentType("application/pdf"));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void marcarACaixaIncluiNoProjetoEDesmarcarRetira() throws Exception {
        Contato ze = contato(ana, "Zé");
        Integrante noFestival = naEquipe(projeto, ze);
        DocumentoPessoal rg = enviarGeral(ze, categoriaPropria(ana, "RG"), "rg.pdf");
        DocumentoPessoal cv = enviarGeral(ze, categoriaPropria(ana, "Currículo"), "cv.pdf");

        salvarCaixas(ze, projeto.getId(), rg.getId());
        List<Documento> docs = noProjeto(noFestival);
        assertEquals(1, docs.size());
        assertEquals("RG", docs.getFirst().getTipo());
        assertEquals(rg.getId(), docs.getFirst().getOrigem().getId());
        assertNotEquals(rg.getNomeArmazenado(), docs.getFirst().getNomeArmazenado(), "o projeto tem a sua cópia do arquivo");
        mvc.perform(get("/projetos/" + projeto.getId() + "/documentos"))
                .andExpect(content().string(containsString("rg.pdf")));

        // troca: tira o RG e coloca o currículo
        salvarCaixas(ze, projeto.getId(), cv.getId());
        docs = noProjeto(noFestival);
        assertEquals(1, docs.size());
        assertEquals("Currículo", docs.getFirst().getTipo());

        // nenhuma marcada
        salvarCaixas(ze, projeto.getId());
        assertTrue(noProjeto(noFestival).isEmpty());
        assertEquals(2, pessoais.findByContatoIdAndExcluidoEmIsNullOrderByEnviadoEmDesc(ze.getId()).size(), "os gerais continuam no perfil");
    }

    @Test
    @WithMockUser("ana@teste.com")
    void editarOGeralAtualizaOsProjetosEExcluirTiraDeles() throws Exception {
        Contato ze = contato(ana, "Zé");
        Integrante noFestival = naEquipe(projeto, ze);
        DocumentoPessoal rg = enviarGeral(ze, categoriaPropria(ana, "RG"), "rg.pdf");
        salvarCaixas(ze, projeto.getId(), rg.getId());

        mvc.perform(post("/pessoas/perfil/" + ze.getId() + "/documentos/" + rg.getId()).with(csrf())
                        .param("categoriaId", rg.getCategoria().getId().toString()).param("validade", "2030-05-01"))
                .andExpect(redirectedUrl("/pessoas/perfil/" + ze.getId() + "#documentos"));
        limparCache();
        assertEquals(LocalDate.of(2030, 5, 1), noProjeto(noFestival).getFirst().getValidade());

        mvc.perform(post("/pessoas/perfil/" + ze.getId() + "/documentos/" + rg.getId() + "/excluir").with(csrf()))
                .andExpect(redirectedUrl("/pessoas/perfil/" + ze.getId() + "#documentos"));
        limparCache();
        assertTrue(noProjeto(noFestival).isEmpty());
        assertTrue(pessoais.findById(rg.getId()).orElseThrow().isNaLixeira(), "vai para a lixeira, não some");
    }

    @Test
    @WithMockUser("ana@teste.com")
    void documentoEnviadoDiretoNoProjetoPodeVirarGeral() throws Exception {
        Contato ze = contato(ana, "Zé");
        Integrante i = naEquipe(projeto, ze);
        Opcao rg = categoriaPropria(ana, "RG");
        mvc.perform(multipart("/projetos/" + projeto.getId() + "/documentos")
                .file(new MockMultipartFile("arquivo", "rg-antigo.pdf", "application/pdf", "%PDF-1.4".getBytes()))
                .param("donoId", i.getId().toString()).param("categoriaId", rg.getId().toString()).with(csrf()));
        Documento direto = noProjeto(i).getFirst();
        limparCache();

        mvc.perform(post("/pessoas/perfil/" + ze.getId() + "/tornar-geral/" + direto.getId()).with(csrf()))
                .andExpect(redirectedUrl("/pessoas/perfil/" + ze.getId() + "#documentos"));
        limparCache();

        DocumentoPessoal geral = pessoais.findByContatoIdAndExcluidoEmIsNullOrderByEnviadoEmDesc(ze.getId()).getFirst();
        assertEquals("rg-antigo.pdf", geral.getNomeOriginal());
        assertEquals(geral.getId(), documentos.findById(direto.getId()).orElseThrow().getOrigem().getId());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void perfilForaDoProjetoNaoPodeSerIncluido() throws Exception {
        Contato ze = contato(ana, "Zé");
        DocumentoPessoal rg = enviarGeral(ze, categoriaPropria(ana, "RG"), "rg.pdf");

        mvc.perform(post("/pessoas/perfil/" + ze.getId() + "/projetos/" + projeto.getId()).with(csrf())
                        .param("documentos", rg.getId().toString()))
                .andExpect(flash().attribute("erro", "Esta pessoa não está na equipe deste projeto."));
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void perfilEDocumentosDeOutraPessoaNaoAbrem() throws Exception {
        Contato ze = contato(ana, "Zé");
        DocumentoPessoal doc = pessoais.save(new DocumentoPessoal(ze, categoriaPropria(ana, "RG"), "rg.pdf",
                "nao-existe-" + System.nanoTime() + ".pdf", "application/pdf", 1, null, java.time.LocalDateTime.now()));
        limparCache();

        mvc.perform(get("/pessoas/perfil/" + ze.getId())).andExpect(status().isNotFound());
        mvc.perform(get("/pessoas/perfil/documentos/" + doc.getId() + "/arquivo")).andExpect(status().isNotFound());
        mvc.perform(post("/pessoas/perfil/" + ze.getId() + "/documentos/" + doc.getId() + "/excluir").with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void nomesNaEquipeDoProjetoLevamAoPerfil() throws Exception {
        Contato ze = contato(ana, "Zé");
        naEquipe(projeto, ze);
        limparCache();

        mvc.perform(get("/projetos/" + projeto.getId() + "/equipe"))
                .andExpect(content().string(containsString("href=\"/projetos/" + projeto.getId() + "/perfis/" + ze.getId() + "\"")))
                .andExpect(content().string(containsString("href=\"/projetos/" + projeto.getId() + "/pessoas/" + bruno.getId() + "\"")));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void substituirOArquivoMandaOAntigoParaALixeiraEOcupaOLugarNosProjetos() throws Exception {
        Contato ze = contato(ana, "Zé");
        Integrante noFestival = naEquipe(projeto, ze);
        DocumentoPessoal rg = enviarGeral(ze, categoriaPropria(ana, "RG"), "rg-velho.pdf");
        salvarCaixas(ze, projeto.getId(), rg.getId());

        mvc.perform(multipart("/pessoas/perfil/" + ze.getId() + "/documentos/" + rg.getId())
                        .file(new MockMultipartFile("arquivo", "rg-novo.pdf", "application/pdf", "%PDF-1.4 novo".getBytes()))
                        .param("categoriaId", rg.getCategoria().getId().toString()).param("validade", "2031-01-01").with(csrf()))
                .andExpect(redirectedUrl("/pessoas/perfil/" + ze.getId() + "#documentos"))
                .andExpect(flash().attribute("msg", org.hamcrest.Matchers.containsString("substituído")));
        limparCache();

        assertTrue(pessoais.findById(rg.getId()).orElseThrow().isNaLixeira(), "o antigo vai para a lixeira");
        var ativos = pessoais.findByContatoIdAndExcluidoEmIsNullOrderByEnviadoEmDesc(ze.getId());
        assertEquals(1, ativos.size());
        assertEquals("rg-novo.pdf", ativos.getFirst().getNomeOriginal());
        assertEquals(LocalDate.of(2031, 1, 1), ativos.getFirst().getValidade());
        List<Documento> noProj = noProjeto(noFestival);
        assertEquals(1, noProj.size(), "o novo entra no lugar do antigo no projeto");
        assertEquals("rg-novo.pdf", noProj.getFirst().getNomeOriginal());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void editarSemArquivoNaoSubstituiEOPainelTemCancelarETroca() throws Exception {
        Contato ze = contato(ana, "Zé");
        DocumentoPessoal rg = enviarGeral(ze, categoriaPropria(ana, "RG"), "rg.pdf");
        mvc.perform(get("/pessoas/perfil/" + ze.getId()))
                .andExpect(content().string(org.hamcrest.Matchers.stringContainsInOrder(
                        "id=\"editar-" + rg.getId() + "\"", "data-confirmar-se-arquivo=\"Substituir o arquivo de RG?",
                        "Enviar novo arquivo", "data-desfaz-edicao", "Cancelar", "Salvar alterações")));
        mvc.perform(multipart("/pessoas/perfil/" + ze.getId() + "/documentos/" + rg.getId())
                        .param("categoriaId", rg.getCategoria().getId().toString()).with(csrf()))
                .andExpect(flash().attribute("msg", org.hamcrest.Matchers.containsString("atualizado")));
        assertTrue(!pessoais.findById(rg.getId()).orElseThrow().isNaLixeira());
    }
}

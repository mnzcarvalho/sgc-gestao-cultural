package br.edu.aesa.sgc.agenda;

import br.edu.aesa.sgc.contato.Contato;
import br.edu.aesa.sgc.documento.DocumentoPessoal;
import br.edu.aesa.sgc.documento.DocumentoPessoalRepository;
import br.edu.aesa.sgc.documento.PerfilDocumentoService;
import br.edu.aesa.sgc.projeto.Integrante;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;

import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Documentos do perfil: excluir manda para a lixeira (10 dias), com "Desfazer" e restauração. */
class PerfilLixeiraWebTest extends BaseAgenda {

    @Autowired DocumentoPessoalRepository pessoais;
    @Autowired PerfilDocumentoService service;

    private DocumentoPessoal enviar(Contato c, String nome) throws Exception {
        mvc.perform(multipart("/pessoas/perfil/" + c.getId() + "/documentos")
                .file(new MockMultipartFile("arquivo", nome, "application/pdf", "%PDF-1.4".getBytes()))
                .param("categoriaId", categoriaPropria(ana, "RG").getId().toString()).with(csrf()));
        return pessoais.findByContatoIdAndExcluidoEmIsNullOrderByEnviadoEmDesc(c.getId()).getFirst();
    }

    private String base(Contato c) {
        return "/pessoas/perfil/" + c.getId() + "/documentos/";
    }

    @Test
    @WithMockUser("ana@teste.com")
    void excluirMandaParaALixeiraEMostraDesfazer() throws Exception {
        Contato ze = contato(ana, "Zé");
        DocumentoPessoal rg = enviar(ze, "rg.pdf");

        var resultado = mvc.perform(post(base(ze) + rg.getId() + "/excluir").with(csrf()))
                .andExpect(redirectedUrl("/pessoas/perfil/" + ze.getId() + "#documentos"))
                .andExpect(flash().attribute("desfazer", rg.getId()))
                .andReturn();
        limparCache();

        assertTrue(pessoais.findById(rg.getId()).orElseThrow().isNaLixeira());
        assertTrue(pessoais.findByContatoIdAndExcluidoEmIsNullOrderByEnviadoEmDesc(ze.getId()).isEmpty());

        // a página seguinte mostra o "Desfazer" e o documento na lixeira, não na lista
        mvc.perform(get("/pessoas/perfil/" + ze.getId()).flashAttrs(resultado.getFlashMap()))
                .andExpect(content().string(containsString("Desfazer")))
                .andExpect(content().string(containsString("data-desfazer=\"5\"")))
                .andExpect(content().string(containsString("1 documento deste perfil está na lixeira")));
        // a lixeira fica em página própria, no menu lateral
        mvc.perform(get("/lixeira"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("rg.pdf")))
                .andExpect(content().string(containsString("apagado em 10 dias")))
                .andExpect(content().string(containsString("/lixeira/" + rg.getId() + "/restaurar")));
        mvc.perform(get("/Lixeira")).andExpect(status().isOk());
        // sem acabar de excluir, nada de "Desfazer"
        mvc.perform(get("/pessoas/perfil/" + ze.getId()))
                .andExpect(content().string(not(containsString("data-desfazer"))));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void desfazerDevolveODocumentoEOsProjetosEmQueEstava() throws Exception {
        Contato ze = contato(ana, "Zé");
        Integrante i = naEquipe(projeto, ze);
        DocumentoPessoal rg = enviar(ze, "rg.pdf");
        mvc.perform(post("/pessoas/perfil/" + ze.getId() + "/projetos/" + projeto.getId()).with(csrf())
                .param("documentos", rg.getId().toString()));
        limparCache();
        assertEquals(1, documentos.findByDonoIdOrderByEnviadoEmDesc(i.getId()).size());

        mvc.perform(post(base(ze) + rg.getId() + "/excluir").with(csrf()));
        limparCache();
        assertTrue(documentos.findByDonoIdOrderByEnviadoEmDesc(i.getId()).isEmpty(), "sai do projeto");

        mvc.perform(post(base(ze) + rg.getId() + "/restaurar").with(csrf()))
                .andExpect(flash().attribute("msg", "Documento restaurado e incluído de novo em 1 projeto."));
        limparCache();
        assertFalse(pessoais.findById(rg.getId()).orElseThrow().isNaLixeira());
        var noProjeto = documentos.findByDonoIdOrderByEnviadoEmDesc(i.getId());
        assertEquals(1, noProjeto.size());
        assertEquals(rg.getId(), noProjeto.getFirst().getOrigem().getId());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void documentoNaLixeiraNaoPodeSerEditadoNemIncluido() throws Exception {
        Contato ze = contato(ana, "Zé");
        naEquipe(projeto, ze);
        DocumentoPessoal rg = enviar(ze, "rg.pdf");
        mvc.perform(post(base(ze) + rg.getId() + "/excluir").with(csrf()));
        limparCache();

        mvc.perform(post(base(ze) + rg.getId()).with(csrf()).param("categoriaId", rg.getCategoria().getId().toString()))
                .andExpect(status().isNotFound());
        mvc.perform(post("/pessoas/perfil/" + ze.getId() + "/projetos/" + projeto.getId()).with(csrf())
                        .param("documentos", rg.getId().toString()))
                .andExpect(flash().attribute("erro", "Algum documento escolhido não é desta pessoa."));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void apagarDeVezSoValeParaOQueEstaNaLixeira() throws Exception {
        Contato ze = contato(ana, "Zé");
        DocumentoPessoal rg = enviar(ze, "rg.pdf");

        mvc.perform(post("/lixeira/" + rg.getId() + "/apagar-de-vez").with(csrf()))
                .andExpect(flash().attribute("erro", "Só dá para apagar de vez o que já está na lixeira."));
        mvc.perform(post(base(ze) + rg.getId() + "/excluir").with(csrf()));
        mvc.perform(post("/lixeira/" + rg.getId() + "/apagar-de-vez").with(csrf()))
                .andExpect(redirectedUrl("/lixeira"))
                .andExpect(flash().attribute("msg", "Documento apagado de vez."));
        limparCache();
        assertTrue(pessoais.findById(rg.getId()).isEmpty());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void restaurarPelaPaginaDaLixeira() throws Exception {
        Contato ze = contato(ana, "Zé");
        DocumentoPessoal rg = enviar(ze, "rg.pdf");
        mvc.perform(post(base(ze) + rg.getId() + "/excluir").with(csrf()));
        mvc.perform(post("/lixeira/" + rg.getId() + "/restaurar").with(csrf()))
                .andExpect(redirectedUrl("/lixeira"))
                .andExpect(flash().attribute("msg", "Documento restaurado."));
        limparCache();
        assertFalse(pessoais.findById(rg.getId()).orElseThrow().isNaLixeira());
        mvc.perform(get("/lixeira")).andExpect(content().string(containsString("A lixeira está vazia.")));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void historicoDePessoasRegistraEnvioExclusaoERestauracao() throws Exception {
        Contato ze = contato(ana, "Zé");
        DocumentoPessoal rg = enviar(ze, "rg.pdf");
        mvc.perform(post(base(ze) + rg.getId() + "/excluir").with(csrf()));
        mvc.perform(post(base(ze) + rg.getId() + "/restaurar").with(csrf()));
        mvc.perform(post(base(ze) + rg.getId() + "/excluir").with(csrf()));
        mvc.perform(post("/lixeira/" + rg.getId() + "/apagar-de-vez").with(csrf()));

        mvc.perform(get("/historico").param("aba", "pessoas"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Você enviou o documento &quot;RG&quot; de Zé (rg.pdf).")))
                .andExpect(content().string(containsString("Você excluiu o documento &quot;RG&quot; de Zé (foi para a lixeira).")))
                .andExpect(content().string(containsString("Você restaurou o documento &quot;RG&quot; de Zé da lixeira.")))
                .andExpect(content().string(containsString("Você apagou de vez o documento &quot;RG&quot; de Zé.")))
                .andExpect(content().string(containsString("aba=pessoas&amp;pessoa=" + ze.getId())));
        // a aba Projetos continua sendo a padrão e não mostra isso
        mvc.perform(get("/historico"))
                .andExpect(content().string(containsString("Escolha um projeto")))
                .andExpect(content().string(not(containsString("Você excluiu o documento"))));
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void historicoDePessoasEhSoDeQuemCadastrou() throws Exception {
        Contato ze = contato(ana, "Zé Secreto");
        pessoais.save(new DocumentoPessoal(ze, categoriaPropria(ana, "RG"), "rg.pdf",
                "x-" + System.nanoTime() + ".pdf", "application/pdf", 1, null, LocalDateTime.now()));
        mvc.perform(get("/historico").param("aba", "pessoas"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Zé Secreto"))));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void limpezaAutomaticaFicaNoHistorico() throws Exception {
        Contato ze = contato(ana, "Zé");
        DocumentoPessoal velho = enviar(ze, "velho.pdf");
        velho.mandarParaLixeira(LocalDateTime.now().minusDays(11), List.of());
        pessoais.saveAndFlush(velho);
        service.limparLixeira();
        mvc.perform(get("/historico").param("aba", "pessoas"))
                .andExpect(content().string(containsString("A lixeira apagou de vez o documento &quot;RG&quot; de Zé depois de 10 dias.")));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void limpezaApagaDeVezSoOQuePassouDe10Dias() throws Exception {
        Contato ze = contato(ana, "Zé");
        DocumentoPessoal velho = enviar(ze, "velho.pdf");
        DocumentoPessoal novo = enviar(ze, "novo.pdf");
        velho.mandarParaLixeira(LocalDateTime.now().minusDays(11), List.of());
        novo.mandarParaLixeira(LocalDateTime.now().minusDays(9), List.of());
        pessoais.saveAllAndFlush(List.of(velho, novo));

        assertEquals(1, service.limparLixeira());
        limparCache();
        assertTrue(pessoais.findById(velho.getId()).isEmpty());
        assertTrue(pessoais.findById(novo.getId()).isPresent());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void documentoNaLixeiraNaoImpedeApagarOPerfil() throws Exception {
        Contato ze = contato(ana, "Zé");
        DocumentoPessoal rg = enviar(ze, "rg.pdf");
        mvc.perform(post(base(ze) + rg.getId() + "/excluir").with(csrf()));
        limparCache();

        mvc.perform(post("/contatos/" + ze.getId() + "/excluir").with(csrf()))
                .andExpect(redirectedUrl("/pessoas"));
        limparCache();
        assertTrue(pessoais.findById(rg.getId()).isEmpty());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void outraPessoaNaoRestauraNemApaga() throws Exception {
        Contato ze = contato(ana, "Zé");
        DocumentoPessoal rg = pessoais.save(new DocumentoPessoal(ze, categoriaPropria(ana, "RG"), "rg.pdf",
                "x-" + System.nanoTime() + ".pdf", "application/pdf", 1, null, LocalDateTime.now()));
        rg.mandarParaLixeira(LocalDateTime.now(), List.of());
        limparCache();

        mvc.perform(post(base(ze) + rg.getId() + "/restaurar").with(csrf())).andExpect(status().isNotFound());
        mvc.perform(post("/lixeira/" + rg.getId() + "/restaurar").with(csrf())).andExpect(status().isNotFound());
        mvc.perform(post("/lixeira/" + rg.getId() + "/apagar-de-vez").with(csrf())).andExpect(status().isNotFound());
        mvc.perform(get("/lixeira")).andExpect(content().string(not(containsString("rg.pdf"))));
    }
}

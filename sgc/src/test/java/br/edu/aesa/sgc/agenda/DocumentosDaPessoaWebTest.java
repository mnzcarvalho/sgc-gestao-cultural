package br.edu.aesa.sgc.agenda;

import br.edu.aesa.sgc.catalogo.Opcao;
import br.edu.aesa.sgc.contato.Contato;
import br.edu.aesa.sgc.documento.Documento;
import br.edu.aesa.sgc.projeto.Integrante;
import br.edu.aesa.sgc.projeto.Papel;
import br.edu.aesa.sgc.projeto.Projeto;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;

import java.time.LocalDate;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Na página da pessoa da agenda aparecem, e se editam, todos os documentos dela. */
class DocumentosDaPessoaWebTest extends BaseAgenda {

    @Test
    @WithMockUser("ana@teste.com")
    void mostraOsDocumentosDeTodosOsProjetos() throws Exception {
        Contato ze = contato(ana, "Zé");
        Opcao rg = categoriaPropria(ana, "RG do Zé");
        Integrante noFestival = naEquipe(projeto, ze);
        Projeto outro = new Projeto("Mostra", null, null);
        outro.adicionarPessoa(ana, Papel.CRIADOR);
        outro = projetos.saveAndFlush(outro);
        Integrante naMostra = naEquipe(outro, ze);
        documentoDe(projeto, noFestival, rg, "rg-ze.pdf");
        documentoDe(outro, naMostra, rg, "contrato-ze.pdf");
        limparCache();

        mvc.perform(get("/pessoas/perfil/" + ze.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("rg-ze.pdf")))
                .andExpect(content().string(containsString("contrato-ze.pdf")))
                .andExpect(content().string(containsString("Festival")))
                .andExpect(content().string(containsString("Mostra")))
                .andExpect(content().string(containsString("Enviados direto neste projeto")));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void editarEExcluirVoltamParaAPessoa() throws Exception {
        Contato ze = contato(ana, "Zé");
        Opcao rg = categoriaPropria(ana, "RG");
        Opcao cv = categoriaPropria(ana, "Currículo");
        Documento doc = documentoDe(projeto, naEquipe(projeto, ze), rg, "rg.pdf");
        limparCache();

        mvc.perform(post("/documentos/" + doc.getId()).with(csrf()).param("contato", ze.getId().toString())
                        .param("categoriaId", cv.getId().toString()).param("validade", "2027-01-31"))
                .andExpect(redirectedUrl("/pessoas/perfil/" + ze.getId() + "#projetos"));
        Documento editado = documentos.findById(doc.getId()).orElseThrow();
        assertEquals("Currículo", editado.getTipo());
        assertEquals(LocalDate.of(2027, 1, 31), editado.getValidade());

        mvc.perform(post("/documentos/" + doc.getId() + "/excluir").with(csrf()).param("contato", ze.getId().toString()))
                .andExpect(redirectedUrl("/pessoas/perfil/" + ze.getId() + "#projetos"));
        assertTrue(documentos.findById(doc.getId()).isEmpty());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void enviarPelaPaginaDaPessoaVoltaParaEla() throws Exception {
        Contato ze = contato(ana, "Zé");
        Opcao rg = categoriaPropria(ana, "RG");
        Integrante i = naEquipe(projeto, ze);
        limparCache();
        mvc.perform(multipart("/projetos/" + projeto.getId() + "/documentos")
                        .file(new MockMultipartFile("arquivo", "rg.pdf", "application/pdf", "%PDF-1.4".getBytes()))
                        .param("donoId", i.getId().toString()).param("categoriaId", rg.getId().toString())
                        .param("contato", ze.getId().toString()).with(csrf()))
                .andExpect(redirectedUrl("/pessoas/perfil/" + ze.getId() + "#projetos"))
                .andExpect(flash().attributeExists("msg"));
        assertEquals(1, documentos.countByDonoContatoId(ze.getId()));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void foraDeProjetoAvisaQuePrecisaEntrarNaEquipe() throws Exception {
        Contato ze = contato(ana, "Zé");
        mvc.perform(get("/pessoas/perfil/" + ze.getId()))
                .andExpect(content().string(containsString("ainda não está em nenhum projeto")));
        mvc.perform(get("/contatos/novo"))
                .andExpect(content().string(not(containsString("ainda não está em nenhum projeto"))));
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void contatoDeOutraPessoaNaoAbre() throws Exception {
        Contato ze = contato(ana, "Zé");
        mvc.perform(get("/contatos/" + ze.getId() + "/editar")).andExpect(status().isNotFound());
        mvc.perform(get("/pessoas/perfil/" + ze.getId())).andExpect(status().isNotFound());
    }
}

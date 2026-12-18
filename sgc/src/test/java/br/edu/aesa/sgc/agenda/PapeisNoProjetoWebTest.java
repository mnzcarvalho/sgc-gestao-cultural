package br.edu.aesa.sgc.agenda;

import br.edu.aesa.sgc.catalogo.Opcao;
import br.edu.aesa.sgc.contato.Contato;
import br.edu.aesa.sgc.documento.Documento;
import br.edu.aesa.sgc.projeto.Integrante;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Papéis: o gerente cuida das pessoas e dos documentos delas (só disso);
 * o colaborador só mexe no próprio documento.
 */
class PapeisNoProjetoWebTest extends BaseAgenda {

    private Integrante integrante(br.edu.aesa.sgc.usuario.Usuario u) {
        return recarregar().integranteDoUsuario(u.getId()).orElseThrow();
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void gerenteMexeNosDocumentosDeQuemTemConta() throws Exception {
        Opcao rg = categoriaPropria(bruno, "RG");
        Documento daCarla = documentoDe(projeto, integrante(carla), categoriaPropria(ana, "CPF"), "cpf.pdf");
        limparCache();

        mvc.perform(multipart("/projetos/" + projeto.getId() + "/documentos")
                        .file(new MockMultipartFile("arquivo", "rg.pdf", "application/pdf", "%PDF".getBytes()))
                        .param("categoriaId", rg.getId().toString())
                        .param("donoId", integrante(carla).getId().toString()).with(csrf()))
                .andExpect(status().is3xxRedirection());
        mvc.perform(post("/documentos/" + daCarla.getId() + "/excluir").with(csrf()))
                .andExpect(status().is3xxRedirection());
        limparCache();
        assertTrue(documentos.findById(daCarla.getId()).isEmpty());
    }

    @Test
    @WithMockUser("carla@teste.com")
    void colaboradorSoMexeNoProprioDocumento() throws Exception {
        Documento meu = documentoDe(projeto, integrante(carla), categoriaPropria(ana, "RG"), "rg.pdf");
        Documento doBruno = documentoDe(projeto, integrante(bruno), categoriaPropria(ana, "CPF"), "cpf.pdf");
        limparCache();

        mvc.perform(post("/documentos/" + doBruno.getId() + "/excluir").with(csrf()))
                .andExpect(status().isNotFound());   // nem enxerga
        mvc.perform(post("/documentos/" + meu.getId() + "/excluir").with(csrf()))
                .andExpect(status().is3xxRedirection());
        limparCache();
        assertTrue(documentos.findById(meu.getId()).isEmpty());
        assertTrue(documentos.findById(doBruno.getId()).isPresent());
    }

    @Test
    @WithMockUser("carla@teste.com")
    void colaboradorNaoMexeEmDocumentosDePerfisMesmoSendoDele() throws Exception {
        // perfil da Carla que entrou na equipe quando ela ainda era gestora
        Contato daCarla = contato(carla, "Zé");
        Integrante ze = naEquipe(projeto, daCarla);
        Opcao rg = categoriaPropria(carla, "RG");
        Documento doZe = documentoDe(projeto, ze, rg, "ze.pdf");
        limparCache();

        mvc.perform(multipart("/projetos/" + projeto.getId() + "/documentos")
                        .file(new MockMultipartFile("arquivo", "rg.pdf", "application/pdf", "%PDF".getBytes()))
                        .param("categoriaId", rg.getId().toString())
                        .param("donoId", ze.getId().toString()).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/documentos/" + doZe.getId() + "/excluir").with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/pessoas/perfil/" + daCarla.getId() + "/projetos/" + projeto.getId()).with(csrf()))
                .andExpect(status().isForbidden());
        limparCache();
        assertTrue(documentos.findById(doZe.getId()).isPresent());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void gerenteNaoMexeNoOrcamentoNemNoProjeto() throws Exception {
        mvc.perform(post("/projetos/" + projeto.getId() + "/orcamento").with(csrf())
                        .param("etapa", "PRODUCAO").param("descricao", "Som").param("valorUnitario", "10"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/projetos/" + projeto.getId() + "/orcamento/limite").with(csrf()).param("limite", "1"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/projetos/" + projeto.getId() + "/editar")).andExpect(status().isForbidden());
    }
}

package br.edu.aesa.sgc.agenda;

import br.edu.aesa.sgc.catalogo.Opcao;
import br.edu.aesa.sgc.documento.Documento;
import br.edu.aesa.sgc.projeto.Integrante;
import org.junit.jupiter.api.Test;
import org.springframework.security.test.context.support.WithMockUser;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Mais de um documento da mesma categoria para a mesma pessoa: o último enviado é o atual, os outros são versões anteriores. */
class VersoesDeDocumentoWebTest extends BaseAgenda {

    private Documento enviar(Integrante dono, Opcao categoria, String arquivo, LocalDate validade, LocalDateTime quando) {
        return documentos.saveAndFlush(new Documento(projeto, dono, categoria, arquivo, "arq-" + arquivo + System.nanoTime(),
                "application/pdf", 1, validade, quando));
    }

    private Integrante daCarla() {
        return recarregar().integranteDoUsuario(carla.getId()).orElseThrow();
    }

    @Test
    @WithMockUser("ana@teste.com")
    void versaoMaisNovaApareceEAAntigaFicaRecolhida() throws Exception {
        Opcao certidao = categoriaPropria(ana, "Certidão FGTS");
        enviar(daCarla(), certidao, "fgts-2025.pdf", LocalDate.now().minusDays(20), LocalDateTime.now().minusDays(60));
        enviar(daCarla(), certidao, "fgts-2026.pdf", LocalDate.now().plusDays(120), LocalDateTime.now().minusDays(1));
        limparCache();

        mvc.perform(get("/projetos/" + projeto.getId() + "/documentos"))
                .andExpect(status().isOk())
                .andExpect(content().string(stringContainsInOrder("fgts-2026.pdf", "+ 1 versão anterior", "versao-anterior", "fgts-2025.pdf")))
                .andExpect(content().string(containsString("1 versão anterior guardada")))
                .andExpect(content().string(not(containsString("1 vencido"))));   // a antiga não é pendência
    }

    @Test
    @WithMockUser("ana@teste.com")
    void documentoRenovadoNaoAlertaComoVencido() throws Exception {
        Opcao rg = categoriaPropria(ana, "Comprovante");
        enviar(daCarla(), rg, "antigo.pdf", LocalDate.now().minusDays(5), LocalDateTime.now().minusDays(40));
        limparCache();
        mvc.perform(get("/")).andExpect(content().string(containsString("Comprovante de Carla")));

        enviar(daCarla(), rg, "novo.pdf", null, LocalDateTime.now());
        limparCache();
        mvc.perform(get("/")).andExpect(content().string(not(containsString("Comprovante de Carla"))));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void categoriasDiferentesNaoSaoVersoes() throws Exception {
        enviar(daCarla(), categoriaPropria(ana, "RG"), "rg.pdf", null, LocalDateTime.now().minusDays(2));
        enviar(daCarla(), categoriaPropria(ana, "CPF"), "cpf.pdf", null, LocalDateTime.now());
        limparCache();
        mvc.perform(get("/projetos/" + projeto.getId() + "/documentos"))
                .andExpect(content().string(containsString("2 documentos")))
                .andExpect(content().string(not(containsString("versão anterior"))));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void novoArquivoPelaEdicaoViraVersaoAtualEGuardaOAnterior() throws Exception {
        Opcao rg = categoriaPropria(ana, "RG");
        Documento antigo = enviar(daCarla(), rg, "rg-velho.pdf", null, LocalDateTime.now().minusDays(3));
        limparCache();
        mvc.perform(get("/documentos/" + antigo.getId() + "/editar"))
                .andExpect(content().string(stringContainsInOrder("data-confirmar-se-arquivo", "Enviar novo arquivo")));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart("/documentos/" + antigo.getId())
                        .file(new org.springframework.mock.web.MockMultipartFile("arquivo", "rg-novo.pdf", "application/pdf", "%PDF-1.4".getBytes()))
                        .param("categoriaId", rg.getId().toString()).param("validade", "2031-02-02")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(flash().attribute("msg", containsString("versão anterior")));
        limparCache();
        mvc.perform(get("/projetos/" + projeto.getId() + "/documentos"))
                .andExpect(content().string(stringContainsInOrder("rg-novo.pdf", "+ 1 versão anterior", "rg-velho.pdf")));
    }
}

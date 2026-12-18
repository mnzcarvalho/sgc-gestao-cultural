package br.edu.aesa.sgc.agenda;

import br.edu.aesa.sgc.projeto.Integrante;
import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.usuario.Usuario;
import org.junit.jupiter.api.Test;
import org.springframework.security.test.context.support.WithMockUser;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Criador e gerentes ajustam a ficha técnica de cada pessoa só dentro de um projeto. */
class FichaNoProjetoWebTest extends BaseAgenda {

    private Integrante integrante(Projeto p, Usuario u) {
        return projetos.findVisivel(p.getId(), ana.getId()).orElseThrow().integranteDoUsuario(u.getId()).orElseThrow();
    }

    private String ficha(Integrante i) {
        return "/projetos/" + projeto.getId() + "/integrantes/" + i.getId() + "/ficha";
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void gerenteAjustaAFichaSoNesteProjeto() throws Exception {
        carla.definirPerfil("Atriz de Olinda.", "https://carla.art");
        usuarios.saveAndFlush(carla);
        Projeto outro = new Projeto("Outro", null, null);
        outro.adicionarPessoa(ana, br.edu.aesa.sgc.projeto.Papel.CRIADOR);
        outro.adicionarPessoa(carla, br.edu.aesa.sgc.projeto.Papel.COLABORADOR);
        outro = projetos.saveAndFlush(outro);
        Integrante daCarla = integrante(projeto, carla);
        limparCache();

        mvc.perform(post(ficha(daCarla)).with(csrf())
                        .param("miniCurriculo", "Atriz e palhaça, 10 anos de frevo.")
                        .param("linkPortfolio", "https://carla.art"))
                .andExpect(redirectedUrl("/projetos/" + projeto.getId() + "/ficha-tecnica#pessoa-" + daCarla.getId()));
        limparCache();

        Integrante aqui = integrante(projeto, carla);
        assertEquals("Atriz e palhaça, 10 anos de frevo.", aqui.getMiniCurriculo());
        assertEquals("https://carla.art", aqui.getLinkPortfolio());   // igual ao dela: continua acompanhando o dela
        assertTrue(aqui.isFichaDoProjeto());
        assertEquals("Atriz de Olinda.", usuarios.findById(carla.getId()).orElseThrow().getMiniCurriculo());
        assertEquals("Atriz de Olinda.", integrante(outro, carla).getMiniCurriculo());

        mvc.perform(get("/projetos/" + projeto.getId() + "/ficha-tecnica"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Atriz e palhaça, 10 anos de frevo.")))
                .andExpect(content().string(containsString("Ajustada só neste projeto")))
                .andExpect(content().string(containsString("ficha-lapis")));

        mvc.perform(post(ficha(daCarla)).with(csrf()).param("voltar", "1"))
                .andExpect(status().is3xxRedirection());
        limparCache();
        assertEquals("Atriz de Olinda.", integrante(projeto, carla).getMiniCurriculo());
        assertFalse(integrante(projeto, carla).isFichaDoProjeto());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void apagarOTextoSoNesteProjetoNaoCaiNoDaPessoa() throws Exception {
        carla.definirPerfil("Atriz de Olinda.", null);
        usuarios.saveAndFlush(carla);
        Integrante daCarla = integrante(projeto, carla);
        limparCache();

        mvc.perform(post(ficha(daCarla)).with(csrf()).param("miniCurriculo", "  ").param("linkPortfolio", ""))
                .andExpect(status().is3xxRedirection());
        limparCache();
        assertEquals("", integrante(projeto, carla).getMiniCurriculo());
        mvc.perform(get("/projetos/" + projeto.getId() + "/ficha-tecnica"))
                .andExpect(content().string(not(containsString("<p class=\"ficha-mini\">Atriz de Olinda."))));
    }

    @Test
    @WithMockUser("carla@teste.com")
    void colaboradorNaoMexeNaFicha() throws Exception {
        Integrante doBruno = integrante(projeto, bruno);
        limparCache();
        mvc.perform(post(ficha(doBruno)).with(csrf()).param("miniCurriculo", "invadido"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/projetos/" + projeto.getId() + "/ficha-tecnica"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("ficha-lapis"))));
        limparCache();
        assertNull(integrante(projeto, bruno).getMiniCurriculo());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void linkInvalidoNaoSalva() throws Exception {
        Integrante daCarla = integrante(projeto, carla);
        limparCache();
        mvc.perform(post(ficha(daCarla)).with(csrf()).param("miniCurriculo", "x").param("linkPortfolio", "carla.art"))
                .andExpect(flash().attribute("erro", containsString("http")));
        limparCache();
        assertFalse(integrante(projeto, carla).isFichaDoProjeto());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void listaDeProjetosMarcaSoOsQueEuCriei() throws Exception {
        Projeto meu = new Projeto("Meu projeto", null, null);
        meu.adicionarPessoa(bruno, br.edu.aesa.sgc.projeto.Papel.CRIADOR);
        projetos.saveAndFlush(meu);
        mvc.perform(get("/projetos"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("class=\"papel-criador\"")))
                .andExpect(content().string(not(stringContainsInOrder("papel-criador", "papel-criador"))));
    }
}

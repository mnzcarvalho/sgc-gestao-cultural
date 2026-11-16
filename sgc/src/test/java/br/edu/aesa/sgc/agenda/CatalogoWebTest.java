package br.edu.aesa.sgc.agenda;

import br.edu.aesa.sgc.catalogo.Opcao;
import br.edu.aesa.sgc.catalogo.TipoOpcao;
import br.edu.aesa.sgc.projeto.Integrante;
import br.edu.aesa.sgc.projeto.Papel;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.security.test.context.support.WithMockUser;

import java.util.Set;

import static br.edu.aesa.sgc.TestesApoio.integrante;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Funções e categorias de documento: padrão do sistema e as criadas por cada pessoa. */
class CatalogoWebTest extends BaseAgenda {

    private boolean existe(TipoOpcao tipo, Long donoId, String nome) {
        return opcoes.visiveis(tipo, Set.of(donoId)).stream().anyMatch(o -> o.getNome().equals(nome) && o.ehDe(donoId));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void criaFuncaoECategoriaPropria() throws Exception {
        mvc.perform(post("/catalogo").with(csrf()).param("tipo", "FUNCAO").param("nome", "  Maquiador  "))
                .andExpect(redirectedUrl("/pessoas"))
                .andExpect(flash().attributeExists("msg"));
        mvc.perform(post("/catalogo").with(csrf()).param("tipo", "CATEGORIA_DOC").param("nome", "Contrato"))
                .andExpect(flash().attributeExists("msg"));

        assertTrue(existe(TipoOpcao.FUNCAO, ana.getId(), "Maquiador"));
        assertTrue(existe(TipoOpcao.CATEGORIA_DOC, ana.getId(), "Contrato"));
        // a opção é só dela
        assertFalse(opcoes.visiveis(TipoOpcao.FUNCAO, Set.of(bruno.getId())).stream().anyMatch(o -> o.getNome().equals("Maquiador")));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void nomeRepetidoIgnoraAcentoEMaiusculaEPadrao() throws Exception {
        funcao(ana, "Maquiador");
        long antes = opcoes.count();

        // repetido contra a própria
        mvc.perform(post("/catalogo").with(csrf()).param("tipo", "FUNCAO").param("nome", "MAQUIADOR"))
                .andExpect(flash().attributeExists("erro"));
        // repetido contra as padrão, sem acento e em maiúsculas
        mvc.perform(post("/catalogo").with(csrf()).param("tipo", "FUNCAO").param("nome", "FOTOGRAFO"))
                .andExpect(flash().attributeExists("erro"));
        mvc.perform(post("/catalogo").with(csrf()).param("tipo", "CATEGORIA_DOC").param("nome", "curriculo"))
                .andExpect(flash().attributeExists("erro"));
        mvc.perform(post("/catalogo").with(csrf()).param("tipo", "CATEGORIA_DOC").param("nome", " comprovante   de RESIDENCIA "))
                .andExpect(flash().attributeExists("erro"));

        assertEquals(antes, opcoes.count());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void mesmoNomeEmTiposDiferentesEhPermitido() throws Exception {
        // "RG" já existe como categoria padrão, mas não como função
        mvc.perform(post("/catalogo").with(csrf()).param("tipo", "FUNCAO").param("nome", "RG"))
                .andExpect(flash().attributeExists("msg"));
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void duasPessoasPodemTerOMesmoNomePersonalizado() throws Exception {
        funcao(ana, "Maquiador");
        mvc.perform(post("/catalogo").with(csrf()).param("tipo", "FUNCAO").param("nome", "Maquiador"))
                .andExpect(flash().attributeExists("msg"));
        assertTrue(existe(TipoOpcao.FUNCAO, bruno.getId(), "Maquiador"));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void nomeCurtoOuLongoEhRecusado() throws Exception {
        long antes = opcoes.count();
        mvc.perform(post("/catalogo").with(csrf()).param("tipo", "FUNCAO").param("nome", " x "))
                .andExpect(flash().attributeExists("erro"));
        mvc.perform(post("/catalogo").with(csrf()).param("tipo", "FUNCAO").param("nome", "   "))
                .andExpect(flash().attributeExists("erro"));
        mvc.perform(post("/catalogo").with(csrf()).param("tipo", "CATEGORIA_DOC").param("nome", "a".repeat(81)))
                .andExpect(flash().attributeExists("erro"));
        assertEquals(antes, opcoes.count());

        // nos limites (2 e 80) aceita
        mvc.perform(post("/catalogo").with(csrf()).param("tipo", "FUNCAO").param("nome", "ab"))
                .andExpect(flash().attributeExists("msg"));
        mvc.perform(post("/catalogo").with(csrf()).param("tipo", "FUNCAO").param("nome", "a".repeat(80)))
                .andExpect(flash().attributeExists("msg"));
        assertEquals(antes + 2, opcoes.count());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void renomeiaAPropria() throws Exception {
        Opcao o = funcao(ana, "Maquiador");
        mvc.perform(post("/catalogo/" + o.getId() + "/renomear").with(csrf()).param("nome", "Maquiadora"))
                .andExpect(flash().attributeExists("msg"));
        assertEquals("Maquiadora", opcoes.findById(o.getId()).orElseThrow().getNome());

        // pode "renomear" para o mesmo nome com outra caixa (ignora a si mesma na checagem de repetido)
        mvc.perform(post("/catalogo/" + o.getId() + "/renomear").with(csrf()).param("nome", "MAQUIADORA"))
                .andExpect(flash().attributeExists("msg"));
        assertEquals("MAQUIADORA", opcoes.findById(o.getId()).orElseThrow().getNome());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void renomearParaNomeJaExistenteOuInvalidoEhRecusado() throws Exception {
        Opcao o = funcao(ana, "Maquiador");
        funcao(ana, "Figurinista");

        mvc.perform(post("/catalogo/" + o.getId() + "/renomear").with(csrf()).param("nome", "figurinista"))
                .andExpect(flash().attributeExists("erro"));
        mvc.perform(post("/catalogo/" + o.getId() + "/renomear").with(csrf()).param("nome", "Músico"))
                .andExpect(flash().attributeExists("erro"));
        mvc.perform(post("/catalogo/" + o.getId() + "/renomear").with(csrf()).param("nome", "a"))
                .andExpect(flash().attributeExists("erro"));
        assertEquals("Maquiador", opcoes.findById(o.getId()).orElseThrow().getNome());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void naoAlteraNemApagaOpcaoPadrao() throws Exception {
        Opcao padrao = br.edu.aesa.sgc.TestesApoio.funcao(opcoes, "Cinegrafista");
        assertTrue(padrao.ehPadrao());

        mvc.perform(post("/catalogo/" + padrao.getId() + "/renomear").with(csrf()).param("nome", "Outro nome"))
                .andExpect(flash().attributeExists("erro"));
        mvc.perform(post("/catalogo/" + padrao.getId() + "/excluir").with(csrf()))
                .andExpect(flash().attributeExists("erro"));

        Opcao depois = opcoes.findById(padrao.getId()).orElseThrow();
        assertEquals("Cinegrafista", depois.getNome());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void naoAlteraNemApagaOpcaoDeOutroUsuario() throws Exception {
        Opcao deAna = funcao(ana, "Maquiador");

        mvc.perform(post("/catalogo/" + deAna.getId() + "/renomear").with(csrf()).param("nome", "Roubada"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/catalogo/" + deAna.getId() + "/excluir").with(csrf()))
                .andExpect(status().isNotFound());
        assertEquals("Maquiador", opcoes.findById(deAna.getId()).orElseThrow().getNome());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void apagarFuncaoEmUsoEhRecusado() throws Exception {
        Opcao f = funcao(ana, "Maquiador");
        integrante(projeto, carla).definirFuncoes(Set.of(f));
        limparCache();

        mvc.perform(post("/catalogo/" + f.getId() + "/excluir").with(csrf()))
                .andExpect(flash().attribute("erro", Matchers.containsString("em uso")));
        assertTrue(opcoes.findById(f.getId()).isPresent());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void apagarCategoriaEmUsoEhRecusado() throws Exception {
        Opcao cat = categoriaPropria(ana, "Contrato");
        Integrante dono = integrante(projeto, carla);
        documentoDe(projeto, dono, cat, "contrato.pdf");
        limparCache();

        mvc.perform(post("/catalogo/" + cat.getId() + "/excluir").with(csrf()))
                .andExpect(flash().attribute("erro", Matchers.containsString("em uso")));
        assertTrue(opcoes.findById(cat.getId()).isPresent());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void apagarOpcaoSemUsoFunciona() throws Exception {
        Opcao f = funcao(ana, "Maquiador");
        Opcao c = categoriaPropria(ana, "Contrato");
        mvc.perform(post("/catalogo/" + f.getId() + "/excluir").with(csrf())).andExpect(flash().attributeExists("msg"));
        mvc.perform(post("/catalogo/" + c.getId() + "/excluir").with(csrf())).andExpect(flash().attributeExists("msg"));
        assertTrue(opcoes.findById(f.getId()).isEmpty());
        assertTrue(opcoes.findById(c.getId()).isEmpty());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void gerenteEscolheCategoriaDoCriadorMasNaoDeOutraPessoa() throws Exception {
        Opcao doCriador = categoriaPropria(ana, "Contrato da Ana");
        Opcao deEva = categoriaPropria(eva, "Segredo da Eva");
        Integrante meu = integrante(projeto, bruno);
        limparCache();

        // na lista da tela de documentos
        mvc.perform(get("/projetos/" + projeto.getId() + "/documentos"))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Contrato da Ana")))
                .andExpect(content().string(Matchers.not(Matchers.containsString("Segredo da Eva"))));

        // enviar com a do criador funciona
        mvc.perform(multipart("/projetos/" + projeto.getId() + "/documentos")
                        .file(new org.springframework.mock.web.MockMultipartFile("arquivo", "doc-do-bruno.pdf", "application/pdf", "abc".getBytes()))
                        .param("categoriaId", doCriador.getId().toString()).with(csrf()))
                .andExpect(flash().attributeExists("msg"));
        // enviar com a de outra pessoa é recusado
        mvc.perform(multipart("/projetos/" + projeto.getId() + "/documentos")
                        .file(new org.springframework.mock.web.MockMultipartFile("arquivo", "outro.pdf", "application/pdf", "abc".getBytes()))
                        .param("categoriaId", deEva.getId().toString()).with(csrf()))
                .andExpect(flash().attributeExists("erro"));

        assertEquals(1, documentos.findByProjetoIdOrderByEnviadoEmDesc(projeto.getId()).size());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void gerenteEscolheFuncaoDoCriadorMasNaoDeOutraPessoa() throws Exception {
        Opcao doCriador = funcao(ana, "Maquiador da Ana");
        Opcao deEva = funcao(eva, "Funcao da Eva");
        Integrante carlaI = integrante(projeto, carla);
        limparCache();

        // gerente: só pode funções em contatos dele, então cria um
        var c = contato(bruno, "Zeca");
        Integrante zeca = naEquipe(recarregar(), c);
        limparCache();

        mvc.perform(get("/projetos/" + projeto.getId() + "/integrantes/" + zeca.getId() + "/funcoes"))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Maquiador da Ana")))
                .andExpect(content().string(Matchers.not(Matchers.containsString("Funcao da Eva"))));

        mvc.perform(post("/projetos/" + projeto.getId() + "/integrantes/" + zeca.getId() + "/funcoes").with(csrf())
                        .param("funcoes", doCriador.getId().toString(), deEva.getId().toString()))
                .andExpect(flash().attributeExists("msg"));
        em.flush();
        em.clear();

        var funcoes = recarregar().integrante(zeca.getId()).orElseThrow().getFuncoes();
        assertEquals(1, funcoes.size());
        assertEquals("Maquiador da Ana", funcoes.iterator().next().getNome());
        assertNotNull(carlaI);
    }
}

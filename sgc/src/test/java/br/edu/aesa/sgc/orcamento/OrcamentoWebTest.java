package br.edu.aesa.sgc.orcamento;

import br.edu.aesa.sgc.projeto.*;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Planilha orçamentária: valores em reais, totais por etapa, teto, CSV, permissões e cópia ao duplicar. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class OrcamentoWebTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired ItemOrcamentoRepository itens;

    Usuario ana, bruno, carla;
    Projeto projeto;

    @BeforeEach
    void preparar() {
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
        bruno = usuarios.save(new Usuario("Bruno", "bruno@teste.com", "hash"));
        carla = usuarios.save(new Usuario("Carla", "carla@teste.com", "hash"));
        Projeto p = new Projeto("Festival", null, null);
        p.adicionarPessoa(ana, Papel.CRIADOR);
        p.adicionarPessoa(bruno, Papel.COLABORADOR);
        projeto = projetos.saveAndFlush(p);
    }

    private void incluir(String etapa, String descricao, String qtd, String valor) throws Exception {
        mvc.perform(post("/projetos/" + projeto.getId() + "/orcamento").with(csrf())
                        .param("etapa", etapa).param("descricao", descricao)
                        .param("quantidade", qtd).param("valorUnitario", valor).param("unidade", "cachê"))
                .andExpect(flash().attributeExists("msg"));
    }

    private List<ItemOrcamento> todos() {
        return itens.findByProjetoIdOrderByEtapaAscPosicaoAscIdAsc(projeto.getId());
    }

    @Test
    void entendeValoresNoJeitoBrasileiro() {
        assertEquals(new BigDecimal("1234.56"), OrcamentoService.dinheiro("1.234,56", "v"));
        assertEquals(new BigDecimal("1234.56"), OrcamentoService.dinheiro("R$ 1.234,56", "v"));
        assertEquals(new BigDecimal("1234.50"), OrcamentoService.dinheiro("1234,5", "v"));
        assertEquals(new BigDecimal("1234.56"), OrcamentoService.dinheiro("1234.56", "v"));
        assertEquals(new BigDecimal("1500.00"), OrcamentoService.dinheiro("1.500", "v"));
        assertEquals(new BigDecimal("1500000.00"), OrcamentoService.dinheiro("1.500.000", "v"));
        assertThrows(RegraDeNegocioException.class, () -> OrcamentoService.dinheiro("abc", "v"));
        assertThrows(RegraDeNegocioException.class, () -> OrcamentoService.dinheiro("-10", "v"));
        assertThrows(RegraDeNegocioException.class, () -> OrcamentoService.dinheiro("", "v"));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void incluiItensECalculaTotaisPorEtapa() throws Exception {
        incluir("PRODUCAO", "Cachê de músico", "4", "1.500,00");
        incluir("PRODUCAO", "Aluguel de som", "2", "800");
        incluir("DIVULGACAO", "Impulsionamento", "1", "400,50");

        List<ItemOrcamento> lista = todos();
        assertEquals(3, lista.size());
        assertEquals(new BigDecimal("6000.00"), lista.stream().filter(i -> i.getDescricao().startsWith("Cachê"))
                .findFirst().orElseThrow().getTotal());

        mvc.perform(get("/projetos/" + projeto.getId() + "/orcamento"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("R$ 8.000,50")))   // total
                .andExpect(content().string(containsString("R$ 7.600,00")))   // subtotal produção
                .andExpect(content().string(containsString("95% do total")));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void itemInvalidoEhRecusado() throws Exception {
        mvc.perform(post("/projetos/" + projeto.getId() + "/orcamento").with(csrf())
                        .param("etapa", "PRODUCAO").param("descricao", "").param("valorUnitario", "10"))
                .andExpect(flash().attributeExists("erro"));
        mvc.perform(post("/projetos/" + projeto.getId() + "/orcamento").with(csrf())
                        .param("etapa", "PRODUCAO").param("descricao", "X").param("quantidade", "0").param("valorUnitario", "10"))
                .andExpect(flash().attributeExists("erro"));
        mvc.perform(post("/projetos/" + projeto.getId() + "/orcamento").with(csrf())
                        .param("descricao", "Sem etapa").param("valorUnitario", "10"))
                .andExpect(flash().attributeExists("erro"));
        assertTrue(todos().isEmpty());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void tetoAvisaQuandoPassa() throws Exception {
        incluir("PRODUCAO", "Palco", "1", "12.000,00");
        mvc.perform(post("/projetos/" + projeto.getId() + "/orcamento/limite").with(csrf()).param("limite", "10.000,00"))
                .andExpect(flash().attributeExists("msg"));
        mvc.perform(get("/projetos/" + projeto.getId() + "/orcamento"))
                .andExpect(content().string(containsString("Passou do teto em R$ 2.000,00")));

        mvc.perform(post("/projetos/" + projeto.getId() + "/orcamento/limite").with(csrf()).param("limite", "20.000"));
        mvc.perform(get("/projetos/" + projeto.getId() + "/orcamento"))
                .andExpect(content().string(containsString("Sobram R$ 8.000,00 (60% usado)")));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void editarMudaEtapaEValorEExcluirTira() throws Exception {
        incluir("PRODUCAO", "Figurino", "1", "500");
        Long id = todos().get(0).getId();
        mvc.perform(post("/orcamento/itens/" + id).with(csrf()).param("etapa", "PRE_PRODUCAO")
                        .param("descricao", "Figurino completo").param("quantidade", "2").param("valorUnitario", "750,00"))
                .andExpect(redirectedUrl("/projetos/" + projeto.getId() + "/orcamento"));
        ItemOrcamento i = itens.findById(id).orElseThrow();
        assertEquals(EtapaOrcamento.PRE_PRODUCAO, i.getEtapa());
        assertEquals(new BigDecimal("1500.00"), i.getTotal());

        mvc.perform(post("/orcamento/itens/" + id + "/excluir").with(csrf()))
                .andExpect(redirectedUrl("/projetos/" + projeto.getId() + "/orcamento"));
        assertTrue(todos().isEmpty());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void csvAbreNoExcelEmPortuguesENaoViraFormula() throws Exception {
        incluir("PRODUCAO", "=HYPERLINK(\"x\")", "1", "10");
        incluir("PRODUCAO", "Som; luz", "3", "1.000,50");
        String csv = mvc.perform(get("/projetos/" + projeto.getId() + "/orcamento.csv"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("attachment")))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(csv.startsWith("﻿Etapa;Descrição"));
        assertTrue(csv.contains("\"'=HYPERLINK(\"\"x\"\")\""), csv);
        assertTrue(csv.contains("\"Som; luz\";;cachê;3,00;1.000,50;3.001,50;"), csv);
        assertTrue(csv.contains("Total geral;;;;;;3.011,50;"), csv);
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void colaboradorVeMasNaoMexe() throws Exception {
        itens.save(new ItemOrcamento(projeto, EtapaOrcamento.PRODUCAO, "Som", null, "diária", BigDecimal.ONE,
                new BigDecimal("100"), null, 0));
        mvc.perform(get("/projetos/" + projeto.getId() + "/orcamento"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Só o criador e os gerentes do projeto alteram o orçamento")));
        mvc.perform(post("/projetos/" + projeto.getId() + "/orcamento").with(csrf())
                        .param("etapa", "PRODUCAO").param("descricao", "X").param("valorUnitario", "1"))
                .andExpect(status().isForbidden());
        Long id = todos().get(0).getId();
        mvc.perform(post("/orcamento/itens/" + id + "/excluir").with(csrf())).andExpect(status().isForbidden());
        mvc.perform(post("/projetos/" + projeto.getId() + "/orcamento/limite").with(csrf()).param("limite", "1"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser("carla@teste.com")
    void quemNaoParticipaNaoVe() throws Exception {
        mvc.perform(get("/projetos/" + projeto.getId() + "/orcamento")).andExpect(status().isNotFound());
        mvc.perform(get("/projetos/" + projeto.getId() + "/orcamento.csv")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void duplicarCopiaOrcamentoETeto() throws Exception {
        incluir("PRODUCAO", "Palco", "1", "3.000");
        mvc.perform(post("/projetos/" + projeto.getId() + "/orcamento/limite").with(csrf()).param("limite", "5.000"));
        mvc.perform(post("/projetos/" + projeto.getId() + "/duplicar").with(csrf()).param("nome", "Festival 2"));
        Projeto copia = projetos.findDoUsuario(ana.getId()).stream().filter(p -> p.getNome().equals("Festival 2"))
                .findFirst().orElseThrow();
        List<ItemOrcamento> copiados = itens.findByProjetoIdOrderByEtapaAscPosicaoAscIdAsc(copia.getId());
        assertEquals(1, copiados.size());
        assertEquals("Palco", copiados.get(0).getDescricao());
        assertEquals(0, new BigDecimal("5000").compareTo(copia.getLimiteOrcamento()));
    }
}

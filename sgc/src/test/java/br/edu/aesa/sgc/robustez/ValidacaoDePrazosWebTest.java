package br.edu.aesa.sgc.robustez;

import br.edu.aesa.sgc.edital.Edital;
import br.edu.aesa.sgc.edital.EditalRepository;
import br.edu.aesa.sgc.projeto.Papel;
import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.projeto.ProjetoRepository;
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

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Datas passadas: projetos e editais novos não aceitam; projetos antigos continuam editáveis com a data que já tinham. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ValidacaoDePrazosWebTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired EditalRepository editais;
    @Autowired Clock relogio;

    Usuario ana;
    LocalDate hoje;

    @BeforeEach
    void preparar() {
        hoje = LocalDate.now(relogio);
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
    }

    private Projeto projeto(LocalDate prazo) {
        Projeto p = new Projeto("Festival", null, prazo);
        p.adicionarPessoa(ana, Papel.CRIADOR);
        return projetos.saveAndFlush(p);
    }

    private Edital edital(Projeto p, LocalDate prazo) {
        return editais.saveAndFlush(new Edital(p, "Edital X", null, prazo, null, List.of()));
    }

    // ---------- projeto ----------

    @Test
    @WithMockUser("ana@teste.com")
    void projetoNovoComPrazoDeOntemEhRecusado() throws Exception {
        mvc.perform(post("/projetos").with(csrf()).param("nome", "Velho").param("prazoFinal", hoje.minusDays(1).toString()))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("projetoForm", "prazoFinal"));
        assertTrue(projetos.findDoUsuario(ana.getId()).isEmpty());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void projetoNovoComPrazoDeHojeOuDeAmanhaEhAceito() throws Exception {
        mvc.perform(post("/projetos").with(csrf()).param("nome", "Hoje").param("prazoFinal", hoje.toString()))
                .andExpect(status().is3xxRedirection());
        mvc.perform(post("/projetos").with(csrf()).param("nome", "Amanha").param("prazoFinal", hoje.plusDays(1).toString()))
                .andExpect(status().is3xxRedirection());
        assertEquals(2, projetos.findDoUsuario(ana.getId()).size());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void projetoNovoSemPrazoEhAceito() throws Exception {
        mvc.perform(post("/projetos").with(csrf()).param("nome", "Sem prazo"))
                .andExpect(status().is3xxRedirection());
        assertNull(projetos.findDoUsuario(ana.getId()).get(0).getPrazoFinal());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void projetoComDataEmFormatoInvalidoVoltaComErroNoCampo() throws Exception {
        mvc.perform(post("/projetos").with(csrf()).param("nome", "X").param("prazoFinal", "31/12/2030"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("projetoForm", "prazoFinal"));
        assertTrue(projetos.findDoUsuario(ana.getId()).isEmpty());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void editarProjetoTrocandoParaDataPassadaEhRecusado() throws Exception {
        Projeto p = projeto(hoje.plusDays(10));

        mvc.perform(post("/projetos/" + p.getId()).with(csrf())
                        .param("nome", "Festival").param("prazoFinal", hoje.minusDays(1).toString()))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("projetoForm", "prazoFinal"));
        assertEquals(hoje.plusDays(10), projetos.findById(p.getId()).orElseThrow().getPrazoFinal());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void projetoAntigoComPrazoPassadoPodeSerSalvoMantendoAMesmaData() throws Exception {
        LocalDate antiga = hoje.minusDays(200);
        Projeto p = projeto(antiga);

        mvc.perform(post("/projetos/" + p.getId()).with(csrf())
                        .param("nome", "Novo nome").param("prazoFinal", antiga.toString()))
                .andExpect(redirectedUrl("/projetos/" + p.getId()));
        Projeto salvo = projetos.findById(p.getId()).orElseThrow();
        assertEquals("Novo nome", salvo.getNome());
        assertEquals(antiga, salvo.getPrazoFinal());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void projetoAntigoNaoPodeTrocarParaOutraDataPassada() throws Exception {
        LocalDate antiga = hoje.minusDays(200);
        Projeto p = projeto(antiga);

        mvc.perform(post("/projetos/" + p.getId()).with(csrf())
                        .param("nome", "Festival").param("prazoFinal", antiga.plusDays(1).toString()))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("projetoForm", "prazoFinal"));
        assertEquals(antiga, projetos.findById(p.getId()).orElseThrow().getPrazoFinal());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void projetoAntigoPodeTerOPrazoLimpoOuMovidoParaOFuturo() throws Exception {
        Projeto p = projeto(hoje.minusDays(5));

        mvc.perform(post("/projetos/" + p.getId()).with(csrf()).param("nome", "Festival"))
                .andExpect(redirectedUrl("/projetos/" + p.getId()));
        assertNull(projetos.findById(p.getId()).orElseThrow().getPrazoFinal());

        mvc.perform(post("/projetos/" + p.getId()).with(csrf())
                        .param("nome", "Festival").param("prazoFinal", hoje.plusDays(3).toString()))
                .andExpect(redirectedUrl("/projetos/" + p.getId()));
        assertEquals(hoje.plusDays(3), projetos.findById(p.getId()).orElseThrow().getPrazoFinal());
    }

    // ---------- edital ----------

    @Test
    @WithMockUser("ana@teste.com")
    void editalNovoComPrazoDeOntemEhRecusado() throws Exception {
        Projeto p = projeto(null);

        mvc.perform(post("/projetos/" + p.getId() + "/editais").with(csrf())
                        .param("nome", "Velho").param("prazoInscricao", hoje.minusDays(1).toString()))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("editalForm", "prazoInscricao"));
        assertTrue(editais.findByProjetoIdOrderByPrazoInscricaoAsc(p.getId()).isEmpty());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void editalNovoComPrazoDeHojeOuDeAmanhaEhAceito() throws Exception {
        Projeto p = projeto(null);

        mvc.perform(post("/projetos/" + p.getId() + "/editais").with(csrf())
                        .param("nome", "Hoje").param("prazoInscricao", hoje.toString()))
                .andExpect(status().is3xxRedirection());
        mvc.perform(post("/projetos/" + p.getId() + "/editais").with(csrf())
                        .param("nome", "Amanha").param("prazoInscricao", hoje.plusDays(1).toString()))
                .andExpect(status().is3xxRedirection());
        assertEquals(2, editais.findByProjetoIdOrderByPrazoInscricaoAsc(p.getId()).size());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void editarEditalParaDataPassadaEhRecusadoMasManterADataAntigaEhAceito() throws Exception {
        Projeto p = projeto(null);
        LocalDate antiga = hoje.minusDays(60);
        Edital e = edital(p, antiga);

        mvc.perform(post("/editais/" + e.getId()).with(csrf())
                        .param("nome", "Edital X").param("prazoInscricao", antiga.plusDays(1).toString()))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("editalForm", "prazoInscricao"));
        assertEquals(antiga, editais.findById(e.getId()).orElseThrow().getPrazoInscricao());

        mvc.perform(post("/editais/" + e.getId()).with(csrf())
                        .param("nome", "Edital renomeado").param("prazoInscricao", antiga.toString()))
                .andExpect(redirectedUrl("/editais/" + e.getId()));
        Edital salvo = editais.findById(e.getId()).orElseThrow();
        assertEquals("Edital renomeado", salvo.getNome());
        assertEquals(antiga, salvo.getPrazoInscricao());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void editarEditalFuturoParaOntemEhRecusado() throws Exception {
        Projeto p = projeto(null);
        Edital e = edital(p, hoje.plusDays(20));

        mvc.perform(post("/editais/" + e.getId()).with(csrf())
                        .param("nome", "Edital X").param("prazoInscricao", hoje.minusDays(1).toString()))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("editalForm", "prazoInscricao"));
        assertEquals(hoje.plusDays(20), editais.findById(e.getId()).orElseThrow().getPrazoInscricao());
    }

    // ---------- duplicar ----------

    @Test
    @WithMockUser("ana@teste.com")
    void duplicarNaoExigeDataEACopiaNasceSemPrazoMesmoComOriginalVencido() throws Exception {
        Projeto original = projeto(hoje.minusDays(30));

        mvc.perform(post("/projetos/" + original.getId() + "/duplicar").with(csrf()).param("nome", "Copia"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("msg"));

        var copia = projetos.findDoUsuario(ana.getId()).stream().filter(x -> x.getNome().equals("Copia")).findFirst().orElseThrow();
        assertNull(copia.getPrazoFinal());
    }
}

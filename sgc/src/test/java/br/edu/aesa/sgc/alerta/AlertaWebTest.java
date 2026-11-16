package br.edu.aesa.sgc.alerta;

import br.edu.aesa.sgc.documento.Documento;
import br.edu.aesa.sgc.documento.DocumentoRepository;
import br.edu.aesa.sgc.edital.Edital;
import br.edu.aesa.sgc.edital.EditalRepository;
import br.edu.aesa.sgc.projeto.Papel;
import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.projeto.ProjetoRepository;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.hamcrest.Matchers;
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
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Alertas da Home: o que aparece para cada pessoa. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AlertaWebTest {

    @Autowired MockMvc mvc;
    @Autowired AlertaService alertas;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired DocumentoRepository documentos;
    @Autowired br.edu.aesa.sgc.catalogo.OpcaoRepository opcoes;
    @Autowired EditalRepository editais;
    @Autowired Clock relogio;

    Usuario ana, carla, davi;
    Projeto projeto;
    LocalDate hoje;

    @BeforeEach
    void preparar() {
        hoje = LocalDate.now(relogio);
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
        carla = usuarios.save(new Usuario("Carla", "carla@teste.com", "hash"));
        davi = usuarios.save(new Usuario("Davi", "davi@teste.com", "hash"));
        projeto = new Projeto("Festival", null, hoje.plusDays(10));
        projeto.adicionarPessoa(ana, Papel.CRIADOR);
        projeto.adicionarPessoa(carla, Papel.COLABORADOR);
        projeto.adicionarPessoa(davi, Papel.COLABORADOR);
        projeto = projetos.saveAndFlush(projeto);
    }

    private void doc(Usuario dono, String tipo, LocalDate validade) {
        documentos.saveAndFlush(new Documento(projeto, br.edu.aesa.sgc.TestesApoio.integrante(projeto, dono),
                br.edu.aesa.sgc.TestesApoio.categoria(opcoes, tipo), tipo + ".pdf", "x-" + tipo + dono.getId(),
                "application/pdf", 1, validade, LocalDateTime.now()));
    }

    @Test
    void criadorVeDocumentosDeTodosOEditalEOPrazoDoProjeto() {
        doc(carla, "RG da Carla", hoje.plusDays(5));
        doc(davi, "CPF do Davi", hoje.minusDays(3));
        doc(carla, "Longe", hoje.plusDays(200));
        editais.saveAndFlush(new Edital(projeto, "Edital X", null, hoje.plusDays(7), null, List.of()));

        var lista = alertas.alertasDe("ana@teste.com");
        var textos = lista.stream().map(AlertaService.Alerta::texto).toList();

        assertEquals(4, lista.size());
        assertTrue(textos.stream().anyMatch(t -> t.contains("RG da Carla") && t.contains("vence em 5 dias")));
        assertTrue(textos.stream().anyMatch(t -> t.contains("CPF do Davi") && t.contains("venceu há 3 dias")));
        assertTrue(textos.stream().anyMatch(t -> t.contains("Edital X") && t.contains("terminam em 7 dias")));
        assertTrue(textos.stream().anyMatch(t -> t.contains("Prazo final do projeto Festival")));
        assertTrue(textos.stream().noneMatch(t -> t.contains("Longe")));
    }

    @Test
    void alertasSaemOrdenadosPelaDataMaisUrgente() {
        doc(carla, "Depois", hoje.plusDays(20));
        doc(carla, "Antes", hoje.minusDays(1));

        var lista = alertas.alertasDe("ana@teste.com");
        assertEquals("Documento", lista.get(0).tipo());
        assertTrue(lista.get(0).texto().contains("Antes"));
    }

    @Test
    void colaboradorVeSoOsAlertasDeDocumentosProprios() {
        doc(carla, "RG da Carla", hoje.plusDays(5));
        doc(davi, "CPF do Davi", hoje.plusDays(5));

        var textos = alertas.alertasDe("carla@teste.com").stream().map(AlertaService.Alerta::texto).toList();

        assertTrue(textos.stream().anyMatch(t -> t.contains("RG da Carla")));
        assertTrue(textos.stream().noneMatch(t -> t.contains("CPF do Davi")));
    }

    @Test
    void naoMostraAlertasDeProjetosDeOutrasPessoas() {
        Usuario eva = usuarios.save(new Usuario("Eva", "eva@teste.com", "hash"));
        doc(carla, "RG da Carla", hoje.plusDays(5));

        assertTrue(alertas.alertasDe("eva@teste.com").isEmpty());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void homeMostraOsAlertas() throws Exception {
        doc(carla, "RG da Carla", hoje.plusDays(5));

        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("RG da Carla")));
    }

    @Test
    void textoDeQuandoVence() {
        LocalDate h = LocalDate.of(2026, 11, 16);
        assertEquals("vence hoje", AlertaService.quando(h, h));
        assertEquals("vence em 1 dia", AlertaService.quando(h.plusDays(1), h));
        assertEquals("venceu há 1 dia", AlertaService.quando(h.minusDays(1), h));
    }
}

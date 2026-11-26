package br.edu.aesa.sgc.projeto;

import br.edu.aesa.sgc.contato.Contato;
import br.edu.aesa.sgc.contato.ContatoRepository;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Ordem da equipe escolhida arrastando: só gestores mudam, e agendas de outras pessoas ficam no lugar. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class OrdemEquipeWebTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired IntegranteRepository integrantes;
    @Autowired ContatoRepository contatos;

    Usuario ana, bruno, carla;
    Projeto projeto;
    Long iAna, iBruno, iCarla, iZeDaAna;

    @BeforeEach
    void preparar() {
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
        bruno = usuarios.save(new Usuario("Bruno", "bruno@teste.com", "hash"));
        carla = usuarios.save(new Usuario("Carla", "carla@teste.com", "hash"));
        Projeto p = new Projeto("Festival", null, null);
        p.adicionarPessoa(ana, Papel.CRIADOR);
        p.adicionarPessoa(bruno, Papel.GERENTE);
        p.adicionarPessoa(carla, Papel.COLABORADOR);
        Contato ze = contatos.save(new Contato(ana, "Zé da Ana", null, null, null));
        p.adicionarContato(ze);
        projeto = projetos.saveAndFlush(p);
        List<Integrante> lista = integrantes.doProjeto(projeto.getId());
        iAna = id(lista, "Ana");
        iBruno = id(lista, "Bruno");
        iCarla = id(lista, "Carla");
        iZeDaAna = id(lista, "Zé da Ana");
    }

    private static Long id(List<Integrante> lista, String nome) {
        return lista.stream().filter(i -> i.getNome().equals(nome)).findFirst().orElseThrow().getId();
    }

    private List<String> ordem() {
        integrantes.flush();
        return integrantes.doProjeto(projeto.getId()).stream().map(Integrante::getNome).toList();
    }

    private MockHttpServletRequestBuilder reordenar(Long... ids) {
        MockHttpServletRequestBuilder req = post("/projetos/" + projeto.getId() + "/equipe/ordem").with(csrf())
                .header("X-SGC-Script", "1");
        for (Long id : ids) {
            req = req.param("ids", id.toString());
        }
        return req;
    }

    @Test
    @WithMockUser("ana@teste.com")
    void criadorReordenaAEquipe() throws Exception {
        mvc.perform(reordenar(iZeDaAna, iCarla, iAna, iBruno)).andExpect(status().isNoContent());
        assertEquals(List.of("Zé da Ana", "Carla", "Ana", "Bruno"), ordem());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void gerenteReordenaSemVerOContatoDaAnaQueFicaNoMesmoLugar() throws Exception {
        // Bruno não vê o "Zé da Ana" (4º lugar). Ele manda só os três que enxerga.
        mvc.perform(reordenar(iCarla, iBruno, iAna)).andExpect(status().isNoContent());
        assertEquals(List.of("Carla", "Bruno", "Ana", "Zé da Ana"), ordem());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void listaIncompletaOuComIdDeOutraAgendaEhRecusada() throws Exception {
        mvc.perform(reordenar(iCarla, iBruno)).andExpect(status().isUnprocessableEntity());
        mvc.perform(reordenar(iCarla, iBruno, iAna, iZeDaAna)).andExpect(status().isUnprocessableEntity());
        assertEquals(List.of("Ana", "Bruno", "Carla", "Zé da Ana"), ordem());
    }

    @Test
    @WithMockUser("carla@teste.com")
    void colaboradorNaoReordena() throws Exception {
        mvc.perform(reordenar(iCarla, iBruno, iAna)).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void semOCabecalhoDoScriptNaoHaRota() throws Exception {
        mvc.perform(post("/projetos/" + projeto.getId() + "/equipe/ordem").with(csrf()).param("ids", iAna.toString()))
                .andExpect(status().is4xxClientError());
    }
}

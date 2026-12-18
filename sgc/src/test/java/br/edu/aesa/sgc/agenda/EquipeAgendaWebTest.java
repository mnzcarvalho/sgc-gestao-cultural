package br.edu.aesa.sgc.agenda;

import br.edu.aesa.sgc.catalogo.Opcao;
import br.edu.aesa.sgc.contato.Contato;
import br.edu.aesa.sgc.projeto.Integrante;
import br.edu.aesa.sgc.projeto.IntegranteRepository;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;

import java.util.Set;
import java.util.stream.Collectors;

import static br.edu.aesa.sgc.TestesApoio.categoria;
import static br.edu.aesa.sgc.TestesApoio.integrante;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Pessoas da agenda particular dentro da equipe de um projeto. */
class EquipeAgendaWebTest extends BaseAgenda {

    @Autowired IntegranteRepository integrantes;

    private String base() {
        return "/projetos/" + projeto.getId();
    }

    private Integrante doContato(Contato c) {
        em.flush();
        em.clear();
        return recarregar().getIntegrantes().stream()
                .filter(i -> i.getContato() != null && i.getContato().getId().equals(c.getId()))
                .findFirst().orElseThrow();
    }

    private Set<String> nomesDasFuncoes(Integrante i) {
        return i.getFuncoes().stream().map(Opcao::getNome).collect(Collectors.toSet());
    }

    // ---------- colocar na equipe ----------

    @Test
    @WithMockUser("ana@teste.com")
    void criadorColocaContatoDaPropriaAgendaComFuncoes() throws Exception {
        Contato zeca = contato(ana, "Zeca");
        Opcao f = funcao(ana, "Maquiador");

        mvc.perform(post(base() + "/equipe/agenda").with(csrf())
                        .param("contatoId", zeca.getId().toString()).param("funcoes", f.getId().toString()))
                .andExpect(redirectedUrl(base() + "/equipe"))
                .andExpect(flash().attributeExists("msg"));

        Integrante i = doContato(zeca);
        assertEquals(Set.of("Maquiador"), nomesDasFuncoes(i));
        assertNull(i.getUsuario());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void gerenteColocaContatoDaPropriaAgenda() throws Exception {
        Contato zeca = contato(bruno, "Zeca");

        mvc.perform(post(base() + "/equipe/agenda").with(csrf()).param("contatoId", zeca.getId().toString()))
                .andExpect(flash().attributeExists("msg"));

        assertNotNull(doContato(zeca));
    }

    @Test
    @WithMockUser("carla@teste.com")
    void colaboradorNaoColocaContato() throws Exception {
        Contato zeca = contato(carla, "Zeca");

        mvc.perform(post(base() + "/equipe/agenda").with(csrf()).param("contatoId", zeca.getId().toString()))
                .andExpect(status().isForbidden());
        assertEquals(0, integrantes.countByContatoId(zeca.getId()));
    }

    @Test
    @WithMockUser("eva@teste.com")
    void quemNaoParticipaRecebeNaoEncontrado() throws Exception {
        Contato zeca = contato(eva, "Zeca");
        mvc.perform(post(base() + "/equipe/agenda").with(csrf()).param("contatoId", zeca.getId().toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void contatoDeOutraAgendaOuInexistenteEhRecusado() throws Exception {
        Contato deBruno = contato(bruno, "Zeca do Bruno");

        mvc.perform(post(base() + "/equipe/agenda").with(csrf()).param("contatoId", deBruno.getId().toString()))
                .andExpect(flash().attributeExists("erro"));
        mvc.perform(post(base() + "/equipe/agenda").with(csrf()).param("contatoId", "999999"))
                .andExpect(flash().attributeExists("erro"));
        mvc.perform(post(base() + "/equipe/agenda").with(csrf()))
                .andExpect(flash().attributeExists("erro"));

        assertEquals(0, integrantes.countByContatoId(deBruno.getId()));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void mesmoContatoDuasVezesEhRecusado() throws Exception {
        Contato zeca = contato(ana, "Zeca");
        String id = zeca.getId().toString();

        mvc.perform(post(base() + "/equipe/agenda").with(csrf()).param("contatoId", id))
                .andExpect(flash().attributeExists("msg"));
        mvc.perform(post(base() + "/equipe/agenda").with(csrf()).param("contatoId", id))
                .andExpect(flash().attributeExists("erro"));

        em.flush();
        assertEquals(1, integrantes.countByContatoId(zeca.getId()));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void contatoNaoGanhaAcessoNemVirouParticipante() throws Exception {
        Contato zeca = contato(ana, "Zeca");
        mvc.perform(post(base() + "/equipe/agenda").with(csrf()).param("contatoId", zeca.getId().toString()));
        em.flush();
        em.clear();

        Integrante i = doContato(zeca);
        assertFalse(i.temLogin());
        assertFalse(i.ehUsuario(ana.getId()));
        // as participações continuam sendo só das três pessoas com login
        assertEquals(3, recarregar().getParticipacoes().size());
        assertTrue(recarregar().getParticipacoes().stream().allMatch(p -> p.getUsuario() != null));
        // e o usuário dono do contato não ganhou nada novo
        assertEquals(1, projetos.findDoUsuario(ana.getId()).size());
    }

    // ---------- quem enxerga a linha ----------

    @Test
    void linhaDoContatoSoApareceParaQuemCadastrou() throws Exception {
        Contato deAna = contato(ana, "Zeca Daana");
        Contato deBruno = contato(bruno, "Yara Dobruno");
        naEquipe(projeto, deAna);
        naEquipe(projeto, deBruno);
        limparCache();
        String url = base();

        mvc.perform(get(url).with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("ana@teste.com")))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Zeca Daana")))
                .andExpect(content().string(Matchers.not(Matchers.containsString("Yara Dobruno"))));
        mvc.perform(get(url).with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("bruno@teste.com")))
                .andExpect(content().string(Matchers.containsString("Yara Dobruno")))
                .andExpect(content().string(Matchers.not(Matchers.containsString("Zeca Daana"))));
        mvc.perform(get(url).with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("carla@teste.com")))
                .andExpect(content().string(Matchers.not(Matchers.containsString("Zeca Daana"))))
                .andExpect(content().string(Matchers.not(Matchers.containsString("Yara Dobruno"))));
    }

    // ---------- funções ----------

    @Test
    @WithMockUser("ana@teste.com")
    void criadorDefineFuncoesDeContatoProprioEDePessoaComLogin() throws Exception {
        Contato zeca = contato(ana, "Zeca");
        Integrante iz = naEquipe(projeto, zeca);
        Opcao f = funcao(ana, "Maquiador");
        Opcao g = funcao(ana, "Figurinista");
        Integrante ic = integrante(projeto, carla);
        limparCache();

        mvc.perform(get(base() + "/integrantes/" + iz.getId() + "/funcoes")).andExpect(status().isOk());
        mvc.perform(post(base() + "/integrantes/" + iz.getId() + "/funcoes").with(csrf())
                        .param("funcoes", f.getId().toString(), g.getId().toString()))
                .andExpect(flash().attributeExists("msg"));
        mvc.perform(post(base() + "/integrantes/" + ic.getId() + "/funcoes").with(csrf())
                        .param("funcoes", f.getId().toString()))
                .andExpect(flash().attributeExists("msg"));

        assertEquals(Set.of("Maquiador", "Figurinista"), nomesDasFuncoes(doContato(zeca)));
        Integrante carlaI = recarregar().integranteDoUsuario(carla.getId()).orElseThrow();
        assertEquals(Set.of("Maquiador"), nomesDasFuncoes(carlaI));

        // sem nenhuma marcada, limpa
        mvc.perform(post(base() + "/integrantes/" + iz.getId() + "/funcoes").with(csrf()))
                .andExpect(flash().attributeExists("msg"));
        assertTrue(nomesDasFuncoes(doContato(zeca)).isEmpty());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void criadorNaoMexeNasFuncoesDoContatoDeOutroGestor() throws Exception {
        Contato deBruno = contato(bruno, "Yara");
        Integrante i = naEquipe(projeto, deBruno);
        Opcao f = funcao(ana, "Maquiador");
        limparCache();

        mvc.perform(post(base() + "/integrantes/" + i.getId() + "/funcoes").with(csrf())
                        .param("funcoes", f.getId().toString()))
                .andExpect(flash().attributeExists("erro"));
        mvc.perform(get(base() + "/integrantes/" + i.getId() + "/funcoes"))
                .andExpect(redirectedUrl(base() + "/equipe"))
                .andExpect(flash().attributeExists("erro"));
        assertTrue(nomesDasFuncoes(doContato(deBruno)).isEmpty());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void gerenteDefineFuncoesDeTodaAEquipeQueEnxerga() throws Exception {
        Contato meu = contato(bruno, "Yara");
        Contato deAna = contato(ana, "Zeca");
        Integrante imeu = naEquipe(projeto, meu);
        Integrante iana = naEquipe(projeto, deAna);
        Integrante icarla = integrante(projeto, carla);
        Opcao f = funcao(ana, "Maquiador");
        limparCache();
        String fid = f.getId().toString();

        mvc.perform(post(base() + "/integrantes/" + imeu.getId() + "/funcoes").with(csrf()).param("funcoes", fid))
                .andExpect(flash().attributeExists("msg"));
        // pessoa com login: o gerente edita as pessoas da equipe
        mvc.perform(post(base() + "/integrantes/" + icarla.getId() + "/funcoes").with(csrf()).param("funcoes", fid))
                .andExpect(flash().attributeExists("msg"));
        // contato de outro gestor ele nem enxerga: "não está neste projeto"
        mvc.perform(post(base() + "/integrantes/" + iana.getId() + "/funcoes").with(csrf()).param("funcoes", fid))
                .andExpect(flash().attributeExists("erro"));

        assertEquals(Set.of("Maquiador"), nomesDasFuncoes(doContato(meu)));
        assertTrue(nomesDasFuncoes(doContato(deAna)).isEmpty());
    }

    @Test
    @WithMockUser("carla@teste.com")
    void colaboradorNaoDefineFuncoes() throws Exception {
        Integrante icarla = integrante(projeto, carla);
        Opcao f = funcao(ana, "Maquiador");
        limparCache();

        mvc.perform(post(base() + "/integrantes/" + icarla.getId() + "/funcoes").with(csrf())
                        .param("funcoes", f.getId().toString()))
                .andExpect(status().isForbidden());
        mvc.perform(get(base() + "/integrantes/" + icarla.getId() + "/funcoes"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void funcoesInvalidasOuDeOutraPessoaSaoIgnoradas() throws Exception {
        Contato zeca = contato(ana, "Zeca");
        Integrante i = naEquipe(projeto, zeca);
        Opcao minha = funcao(ana, "Maquiador");
        Opcao deEva = funcao(eva, "Funcao da Eva");
        Opcao padrao = br.edu.aesa.sgc.TestesApoio.funcao(opcoes, "Cinegrafista");
        Opcao categoria = categoria(opcoes, "RG");
        limparCache();

        mvc.perform(post(base() + "/integrantes/" + i.getId() + "/funcoes").with(csrf())
                        .param("funcoes", minha.getId().toString(), deEva.getId().toString(), "999999",
                                padrao.getId().toString(), categoria.getId().toString()))
                .andExpect(flash().attributeExists("msg"));

        assertEquals(Set.of("Maquiador", "Cinegrafista"), nomesDasFuncoes(doContato(zeca)));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void funcoesInvalidasAoColocarNaEquipeTambemSaoIgnoradas() throws Exception {
        Contato zeca = contato(ana, "Zeca");
        Opcao deEva = funcao(eva, "Funcao da Eva");

        mvc.perform(post(base() + "/equipe/agenda").with(csrf()).param("contatoId", zeca.getId().toString())
                        .param("funcoes", deEva.getId().toString(), "999999"))
                .andExpect(flash().attributeExists("msg"));

        assertTrue(nomesDasFuncoes(doContato(zeca)).isEmpty());
    }

    // ---------- remover ----------

    @Test
    @WithMockUser("ana@teste.com")
    void removeContatoDaEquipeMasMantemNaAgenda() throws Exception {
        Contato zeca = contato(ana, "Zeca");
        Integrante i = naEquipe(projeto, zeca);
        limparCache();

        mvc.perform(post(base() + "/integrantes/" + i.getId() + "/remover").with(csrf()))
                .andExpect(redirectedUrl(base() + "/equipe"))
                .andExpect(flash().attributeExists("msg"));
        em.flush();
        em.clear();

        assertEquals(0, integrantes.countByContatoId(zeca.getId()));
        assertTrue(contatos.findById(zeca.getId()).isPresent());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void naoRemoveContatoComDocumentosNemDeOutroGestorNemPessoaComLogin() throws Exception {
        Contato zeca = contato(ana, "Zeca");
        Integrante comDoc = naEquipe(projeto, zeca);
        documentoDe(projeto, comDoc, categoria(opcoes, "RG"), "zeca-rg.pdf");
        Integrante deBruno = naEquipe(projeto, contato(bruno, "Yara"));
        Integrante icarla = integrante(projeto, carla);
        limparCache();

        mvc.perform(post(base() + "/integrantes/" + comDoc.getId() + "/remover").with(csrf()))
                .andExpect(flash().attributeExists("erro"));
        mvc.perform(post(base() + "/integrantes/" + deBruno.getId() + "/remover").with(csrf()))
                .andExpect(flash().attributeExists("erro"));
        mvc.perform(post(base() + "/integrantes/" + icarla.getId() + "/remover").with(csrf()))
                .andExpect(flash().attributeExists("erro"));

        assertEquals(1, integrantes.countByContatoId(zeca.getId()));
        assertEquals(5, recarregar().getIntegrantes().size());
    }

    @Test
    @WithMockUser("carla@teste.com")
    void colaboradorNaoRemoveContato() throws Exception {
        Integrante i = naEquipe(projeto, contato(ana, "Zeca"));
        limparCache();
        mvc.perform(post(base() + "/integrantes/" + i.getId() + "/remover").with(csrf()))
                .andExpect(status().isForbidden());
    }

    // ---------- histórico ----------

    @Test
    void historicoDasAcoesDeAgendaSoApareceParaOAutor() throws Exception {
        Contato zeca = contato(ana, "Zeca Daana");
        Opcao f = funcao(ana, "Maquiador");
        var ana_ = org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("ana@teste.com");
        mvc.perform(post(base() + "/equipe/agenda").with(ana_).with(csrf()).param("contatoId", zeca.getId().toString()));
        Integrante i = doContato(zeca);
        mvc.perform(post(base() + "/integrantes/" + i.getId() + "/funcoes").with(ana_).with(csrf())
                .param("funcoes", f.getId().toString()));
        mvc.perform(post(base() + "/integrantes/" + i.getId() + "/remover").with(ana_).with(csrf()));
        em.flush();
        em.clear();

        mvc.perform(get(base() + "/historico").with(ana_))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("Zeca Daana")));
        for (String quem : new String[]{"bruno@teste.com", "carla@teste.com"}) {
            mvc.perform(get(base() + "/historico").with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user(quem)))
                    .andExpect(status().isOk())
                    .andExpect(content().string(Matchers.not(Matchers.containsString("Zeca Daana"))));
        }
    }
}

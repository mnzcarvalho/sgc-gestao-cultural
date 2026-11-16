package br.edu.aesa.sgc.agenda;

import br.edu.aesa.sgc.catalogo.Opcao;
import br.edu.aesa.sgc.contato.Contato;
import br.edu.aesa.sgc.projeto.Integrante;
import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.usuario.Usuario;
import org.junit.jupiter.api.Test;
import org.springframework.security.test.context.support.WithMockUser;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static br.edu.aesa.sgc.TestesApoio.integrante;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Duplicar projeto levando (ou não) as pessoas da agenda e as funções. */
class DuplicacaoAgendaWebTest extends BaseAgenda {

    private Projeto copiaDe(Usuario criador) {
        return projetos.findDoUsuario(criador.getId()).stream()
                .filter(p -> !p.getId().equals(projeto.getId())).findFirst().orElseThrow();
    }

    private List<Integrante> contatosDa(Projeto p) {
        return p.getIntegrantes().stream().filter(i -> i.getContato() != null).toList();
    }

    private Set<String> nomes(Integrante i) {
        return i.getFuncoes().stream().map(Opcao::getNome).collect(Collectors.toSet());
    }

    private void duplicar(boolean equipe) throws Exception {
        var req = post("/projetos/" + projeto.getId() + "/duplicar").with(csrf()).param("nome", "Festival 2027");
        if (equipe) {
            req = req.param("copiarEquipe", "true");
        }
        mvc.perform(req).andExpect(status().is3xxRedirection());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void contatosDeQuemDuplicaVaoComAsFuncoes() throws Exception {
        Opcao f = funcao(ana, "Maquiador");
        Contato zeca = contato(ana, "Zeca");
        naEquipe(projeto, zeca).definirFuncoes(Set.of(f));
        limparCache();

        duplicar(true);

        Projeto copia = copiaDe(ana);
        var copiados = contatosDa(copia);
        assertEquals(1, copiados.size());
        assertEquals(zeca.getId(), copiados.get(0).getContato().getId());
        assertEquals(Set.of("Maquiador"), nomes(copiados.get(0)));
        // o original continua igual
        assertEquals(1, contatosDa(recarregar()).size());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void contatosDeOutraPessoaNaoSaoCopiados() throws Exception {
        Contato deAna = contato(ana, "Zeca Daana");
        Contato deBruno = contato(bruno, "Yara Dobruno");
        Opcao f = funcao(ana, "Maquiador");
        naEquipe(projeto, deAna).definirFuncoes(Set.of(f));
        naEquipe(projeto, deBruno);
        limparCache();

        duplicar(true);

        Projeto copia = copiaDe(bruno);
        var copiados = contatosDa(copia);
        assertEquals(1, copiados.size());
        assertEquals(deBruno.getId(), copiados.get(0).getContato().getId());
        assertTrue(copiados.stream().noneMatch(i -> i.getContato().getId().equals(deAna.getId())));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void semCopiarEquipeNaoLevaContatos() throws Exception {
        naEquipe(projeto, contato(ana, "Zeca"));
        limparCache();

        duplicar(false);

        assertTrue(contatosDa(copiaDe(ana)).isEmpty());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void funcoesDePessoasComLoginSaoCopiadas() throws Exception {
        Opcao f = funcao(ana, "Maquiador");
        Opcao g = br.edu.aesa.sgc.TestesApoio.funcao(opcoes, "Cinegrafista");
        integrante(projeto, carla).definirFuncoes(Set.of(f));
        integrante(projeto, bruno).definirFuncoes(Set.of(g));
        integrante(projeto, ana).definirFuncoes(Set.of(f, g));
        limparCache();

        duplicar(true);

        Projeto copia = copiaDe(ana);
        assertEquals(Set.of("Maquiador"), nomes(copia.integranteDoUsuario(carla.getId()).orElseThrow()));
        assertEquals(Set.of("Cinegrafista"), nomes(copia.integranteDoUsuario(bruno.getId()).orElseThrow()));
        assertEquals(Set.of("Maquiador", "Cinegrafista"), nomes(copia.integranteDoUsuario(ana.getId()).orElseThrow()));
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void gerenteQueDuplicaLevaSuasFuncoesMesmoSemCopiarEquipe() throws Exception {
        Opcao g = br.edu.aesa.sgc.TestesApoio.funcao(opcoes, "Cinegrafista");
        integrante(projeto, bruno).definirFuncoes(Set.of(g));
        limparCache();

        duplicar(false);

        Projeto copia = copiaDe(bruno);
        assertEquals(Set.of("Cinegrafista"), nomes(copia.integranteDoUsuario(bruno.getId()).orElseThrow()));
    }
}

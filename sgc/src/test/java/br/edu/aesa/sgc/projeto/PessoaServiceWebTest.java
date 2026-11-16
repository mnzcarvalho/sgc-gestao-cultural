package br.edu.aesa.sgc.projeto;

import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** A lista de colegas (página Pessoas): só quem divide projeto, uma vez por pessoa, ordenada por nome. */
@SpringBootTest
@Transactional
class PessoaServiceWebTest {

    @Autowired PessoaService service;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;

    Usuario ana;

    @BeforeEach
    void preparar() {
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
    }

    private Usuario novo(String nome) {
        return usuarios.save(new Usuario(nome, nome.toLowerCase().replace(' ', '.') + "@teste.com", "hash"));
    }

    private Projeto projeto(String nome, Usuario criador) {
        Projeto p = new Projeto(nome, null, null);
        p.adicionarPessoa(criador, Papel.CRIADOR);
        return projetos.saveAndFlush(p);
    }

    @Test
    void usuarioSemProjetosNaoTemColegas() {
        assertTrue(service.listarColegas("ana@teste.com").isEmpty());
    }

    @Test
    void usuarioSoNoProprioProjetoNaoVeAProprioNome() {
        projeto("Sozinha", ana);
        assertTrue(service.listarColegas("ana@teste.com").isEmpty());
    }

    @Test
    void colegaEmDoisProjetosApareceUmaVezComDoisVinculos() {
        Usuario bruno = novo("Bruno");
        Projeto p1 = projeto("Festival", ana);
        Projeto p2 = projeto("Feira", ana);
        p1.adicionarPessoa(bruno, Papel.GERENTE);
        p2.adicionarPessoa(bruno, Papel.COLABORADOR);
        projetos.flush();

        List<PessoaService.Colega> colegas = service.listarColegas("ana@teste.com");

        assertEquals(1, colegas.size());
        assertEquals("Bruno", colegas.get(0).nome());
        assertEquals(2, colegas.get(0).vinculos().size());
        assertTrue(colegas.get(0).vinculos().stream().anyMatch(v -> v.papel() == Papel.GERENTE && v.projetoNome().equals("Festival")));
        assertTrue(colegas.get(0).vinculos().stream().anyMatch(v -> v.papel() == Papel.COLABORADOR && v.projetoNome().equals("Feira")));
    }

    @Test
    void oProprioUsuarioNuncaApareceMesmoComVariosPapeis() {
        Usuario bruno = novo("Bruno");
        Projeto p = projeto("Festival", bruno);
        p.adicionarPessoa(ana, Papel.GERENTE);
        p.adicionarPessoa(ana, Papel.COLABORADOR);
        projetos.flush();

        List<PessoaService.Colega> colegas = service.listarColegas("ana@teste.com");

        assertEquals(List.of("Bruno"), colegas.stream().map(PessoaService.Colega::nome).toList());
    }

    @Test
    void ordenaPorNomeSemDiferenciarMaiusculas() {
        Projeto p = projeto("Festival", ana);
        p.adicionarPessoa(novo("davi"), Papel.COLABORADOR);
        p.adicionarPessoa(novo("Carla"), Papel.COLABORADOR);
        p.adicionarPessoa(novo("bruno"), Papel.COLABORADOR);
        p.adicionarPessoa(novo("Eva"), Papel.COLABORADOR);
        projetos.flush();

        var nomes = service.listarColegas("ana@teste.com").stream().map(PessoaService.Colega::nome).toList();

        assertEquals(List.of("bruno", "Carla", "davi", "Eva"), nomes);
    }

    @Test
    void colegaComDoisPapeisNoMesmoProjetoTemDoisVinculosDoMesmoProjeto() {
        Usuario bruno = novo("Bruno");
        Projeto p = projeto("Festival", ana);
        p.adicionarPessoa(bruno, Papel.GERENTE);
        p.adicionarPessoa(bruno, Papel.COLABORADOR);
        projetos.flush();

        var colegas = service.listarColegas("ana@teste.com");

        assertEquals(1, colegas.size());
        var vinculos = colegas.get(0).vinculos();
        assertEquals(2, vinculos.size());
        assertTrue(vinculos.stream().allMatch(v -> v.projetoId().equals(p.getId())));
    }

    @Test
    void quemNaoDivideProjetoNaoAparece() {
        Usuario carla = novo("Carla");
        projeto("Do outro lado", carla);
        projeto("Meu", ana);
        assertTrue(service.listarColegas("ana@teste.com").isEmpty());
    }

    @Test
    void colegaTambemApareceQuandoEuSouSoColaborador() {
        Usuario bruno = novo("Bruno");
        Projeto p = projeto("Dele", bruno);
        p.adicionarPessoa(ana, Papel.COLABORADOR);
        projetos.flush();

        var colegas = service.listarColegas("ana@teste.com");

        assertEquals(1, colegas.size());
        assertEquals(Papel.CRIADOR, colegas.get(0).vinculos().get(0).papel());
    }
}

package br.edu.aesa.sgc.demo;

import br.edu.aesa.sgc.edital.EditalRepository;
import br.edu.aesa.sgc.edital.StatusInscricao;
import br.edu.aesa.sgc.projeto.Participacao;
import br.edu.aesa.sgc.projeto.ParticipacaoRepository;
import br.edu.aesa.sgc.projeto.ProjetoRepository;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A carga de demonstração cria 5 contas que colaboram entre si e 10 projetos em fases diferentes, sem duplicar. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
@org.springframework.test.context.TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:sgc-demo;DB_CLOSE_DELAY=-1")
@DirtiesContext
class DadosDemonstracaoTest {

    @Autowired DadosDemonstracao carga;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired ParticipacaoRepository participacoes;
    @Autowired EditalRepository editais;
    @Autowired PasswordEncoder encoder;
    @Autowired MockMvc mvc;

    @Test
    @WithMockUser("marina@sgc-demo.test")
    void cincoContasDezProjetosColaborandoEmFasesDiferentes() throws Exception {
        carga.run(new DefaultApplicationArguments());   // segunda vez: não pode duplicar

        List<Usuario> contas = usuarios.findAll().stream().filter(u -> u.getEmail().endsWith(DadosDemonstracao.DOMINIO)).toList();
        assertEquals(5, contas.size());
        contas.forEach(u -> {
            assertTrue(encoder.matches(DadosDemonstracao.SENHA, u.getSenhaHash()));
            assertNotNull(u.getFoto());
            // cada conta participa de projetos criados por outras pessoas
            assertTrue(participacoes.findDoUsuario(u.getId()).stream()
                    .anyMatch(pa -> pa.getPapel() != br.edu.aesa.sgc.projeto.Papel.CRIADOR), u.getNome());
        });
        assertEquals(10, projetos.count());

        Set<StatusInscricao> fases = editais.findAll().stream().map(e -> e.getStatus()).collect(Collectors.toSet());
        assertTrue(fases.containsAll(Set.of(StatusInscricao.CONCLUIDO, StatusInscricao.EM_EXECUCAO, StatusInscricao.INSCRITO,
                StatusInscricao.PREPARANDO, StatusInscricao.NAO_CONTEMPLADO, StatusInscricao.EM_RECURSO)), fases.toString());

        mvc.perform(get("/")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Documentário Mestres do Agreste")));
        Long mestres = participacoes.findDoUsuario(usuarios.findByEmail("marina@sgc-demo.test").orElseThrow().getId()).stream()
                .map(Participacao::getProjeto).filter(p -> p.getNome().startsWith("Documentário")).findFirst().orElseThrow().getId();
        mvc.perform(get("/projetos/" + mestres)).andExpect(status().isOk());
        mvc.perform(get("/projetos/" + mestres + "/tarefas")).andExpect(status().isOk());
        mvc.perform(get("/projetos/" + mestres + "/orcamento")).andExpect(status().isOk());
    }

    @Test
    void pdfDeExemploEhUmPdf() {
        String pdf = new String(DadosDemonstracao.pdf("Olá (teste)"), java.nio.charset.StandardCharsets.ISO_8859_1);
        assertTrue(pdf.startsWith("%PDF-1.4"));
        assertTrue(pdf.contains("(Olá \\(teste\\)) Tj"));
        assertTrue(pdf.endsWith("%%EOF\n"));
    }
}

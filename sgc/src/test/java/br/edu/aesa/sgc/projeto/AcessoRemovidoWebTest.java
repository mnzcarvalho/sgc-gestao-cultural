package br.edu.aesa.sgc.projeto;

import br.edu.aesa.sgc.TestesApoio;
import br.edu.aesa.sgc.catalogo.OpcaoRepository;
import br.edu.aesa.sgc.documento.Documento;
import br.edu.aesa.sgc.documento.DocumentoRepository;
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

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Documenta o comportamento atual: tirar o único papel de quem já enviou documentos deixa a pessoa na equipe
 * (integrante continua), sem acesso, e os documentos continuam visíveis aos gestores.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AcessoRemovidoWebTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired DocumentoRepository documentos;
    @Autowired OpcaoRepository opcoes;

    Usuario ana, carla;
    Projeto projeto;
    Documento doc;

    @BeforeEach
    void preparar() {
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
        carla = usuarios.save(new Usuario("Carla", "carla@teste.com", "hash"));
        projeto = new Projeto("Festival", null, null);
        projeto.adicionarPessoa(ana, Papel.CRIADOR);
        projeto.adicionarPessoa(carla, Papel.COLABORADOR);
        projeto = projetos.saveAndFlush(projeto);
        doc = documentos.saveAndFlush(new Documento(projeto, TestesApoio.integrante(projeto, carla),
                TestesApoio.categoria(opcoes, "RG"), "rg-da-carla.pdf", "arq-" + System.nanoTime() + ".pdf",
                "application/pdf", 1, null, LocalDateTime.now()));
    }

    private Long idDoPapelDaCarla() {
        return projetos.findVisivel(projeto.getId(), ana.getId()).orElseThrow().getParticipacoes().stream()
                .filter(p -> p.getUsuario().getId().equals(carla.getId())).findFirst().orElseThrow().getId();
    }

    private void removerPapelDaCarla() throws Exception {
        mvc.perform(post("/projetos/" + projeto.getId() + "/equipe/" + idDoPapelDaCarla() + "/remover").with(csrf())
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("ana@teste.com")))
                .andExpect(flash().attributeExists("msg"));
        projetos.flush();
    }

    @Test
    @WithMockUser("ana@teste.com")
    void integranteContinuaNaEquipeDepoisDeRemoverOUnicoPapel() throws Exception {
        removerPapelDaCarla();

        Projeto p = projetos.findVisivel(projeto.getId(), ana.getId()).orElseThrow();
        assertFalse(p.participa(carla.getId()));
        assertTrue(p.integranteDoUsuario(carla.getId()).isPresent());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void documentosDaPessoaSemAcessoContinuamVisiveisParaGestores() throws Exception {
        removerPapelDaCarla();

        mvc.perform(get("/projetos/" + projeto.getId() + "/documentos"))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("rg-da-carla.pdf")));
        // (o arquivo físico não existe neste teste; o que importa é que o documento segue visível ao gestor)
        assertTrue(documentos.findById(doc.getId()).orElseThrow().visivelPara(ana.getId(), true));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void linhaDaEquipeMostraAcessoRemovido() throws Exception {
        removerPapelDaCarla();

        mvc.perform(get("/projetos/" + projeto.getId() + "/equipe"))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("acesso removido")));
    }

    @Test
    @WithMockUser("carla@teste.com")
    void aPessoaSemAcessoNaoEnxergaMaisOProjetoNemOProprioDocumento() throws Exception {
        // Carla perde o papel: troca de usuária só para conferir o 404 (a remoção foi feita direto no domínio).
        Projeto p = projetos.findVisivel(projeto.getId(), ana.getId()).orElseThrow();
        p.removerParticipacao(idDoPapelDaCarla());
        projetos.flush();

        mvc.perform(get("/projetos/" + projeto.getId())).andExpect(status().isNotFound());
        mvc.perform(get("/documentos/" + doc.getId() + "/arquivo")).andExpect(status().isNotFound());
    }
}

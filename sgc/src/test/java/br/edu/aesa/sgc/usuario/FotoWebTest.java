package br.edu.aesa.sgc.usuario;

import br.edu.aesa.sgc.projeto.Papel;
import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.projeto.ProjetoRepository;
import br.edu.aesa.sgc.projeto.RegraDeNegocioException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Foto de perfil: só imagem de verdade, reduzida; vista por quem divide projeto; some ao tirar. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FotoWebTest {

    @Autowired MockMvc mvc;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;

    Usuario ana, bruno, eva;

    @BeforeEach
    void preparar() {
        ana = usuarios.save(new Usuario("Ana", "ana@teste.com", "hash"));
        bruno = usuarios.save(new Usuario("Bruno", "bruno@teste.com", "hash"));
        eva = usuarios.save(new Usuario("Eva", "eva@teste.com", "hash"));
        Projeto p = new Projeto("Festival", null, null);
        p.adicionarPessoa(ana, Papel.CRIADOR);
        p.adicionarPessoa(bruno, Papel.COLABORADOR);
        projetos.saveAndFlush(p);
    }

    static byte[] imagem(int w, int h, String formato) throws Exception {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, formato, out);
        return out.toByteArray();
    }

    @Test
    void reduzParaNoMaximo512EMantemProporcao() throws Exception {
        FotoService.Preparada p = FotoService.preparar(imagem(2000, 1000, "jpeg"));
        BufferedImage lida = ImageIO.read(new ByteArrayInputStream(p.bytes()));
        assertEquals(512, lida.getWidth());
        assertEquals(256, lida.getHeight());
        assertEquals("jpg", p.extensao());
    }

    @Test
    void recusaQuemNaoEhJpegNemPng() {
        assertThrows(RegraDeNegocioException.class, () -> FotoService.preparar("<svg onload=alert(1)>".getBytes()));
        assertThrows(RegraDeNegocioException.class,
                () -> FotoService.preparar(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0, 1, 2}));
    }

    @Test
    void leAOrientacaoDoCelular() {
        byte[] jpeg = {
                (byte) 0xFF, (byte) 0xD8,
                (byte) 0xFF, (byte) 0xE1, 0, 34, 'E', 'x', 'i', 'f', 0, 0,
                'M', 'M', 0, 0x2A, 0, 0, 0, 8,
                0, 1, 0x01, 0x12, 0, 3, 0, 0, 0, 1, 0, 6, 0, 0,
                0, 0, 0, 0,
                (byte) 0xFF, (byte) 0xDA};
        assertEquals(6, FotoService.orientacaoExif(jpeg));
        assertEquals(1, FotoService.orientacaoExif(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xDA, 0, 2}));
    }

    @Test
    @WithMockUser("ana@teste.com")
    void enviaApareceNaContaEDepoisTira() throws Exception {
        mvc.perform(multipart("/conta/foto").file(new MockMultipartFile("foto", "eu.png", "image/png", imagem(40, 40, "png")))
                        .with(csrf()))
                .andExpect(redirectedUrl("/conta"))
                .andExpect(flash().attributeExists("msg"));
        assertNotNull(usuarios.findById(ana.getId()).orElseThrow().getFoto());

        mvc.perform(get("/conta")).andExpect(content().string(containsString("/usuarios/" + ana.getId() + "/foto?v=")));
        mvc.perform(get("/usuarios/" + ana.getId() + "/foto"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("image/")));
        mvc.perform(get("/usuarios/" + bruno.getId() + "/foto")).andExpect(status().isNotFound());   // Bruno não tem foto

        mvc.perform(post("/conta/foto/remover").with(csrf())).andExpect(redirectedUrl("/conta"));
        assertNull(usuarios.findById(ana.getId()).orElseThrow().getFoto());
    }

    @Test
    @WithMockUser("bruno@teste.com")
    void quemDivideProjetoVe() throws Exception {
        String nome = new br.edu.aesa.sgc.documento.ArmazenamentoDeArquivos("target/uploads-teste")
                .guardarBytes(imagem(10, 10, "jpeg"), "jpg");
        ana.definirFoto(nome);
        usuarios.saveAndFlush(ana);
        mvc.perform(get("/usuarios/" + ana.getId() + "/foto")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser("eva@teste.com")
    void quemNaoDivideProjetoNaoVe() throws Exception {
        ana.definirFoto("qualquer.jpg");
        usuarios.saveAndFlush(ana);
        mvc.perform(get("/usuarios/" + ana.getId() + "/foto")).andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser("ana@teste.com")
    void arquivoQueNaoEhImagemVoltaComErro() throws Exception {
        mvc.perform(multipart("/conta/foto").file(new MockMultipartFile("foto", "x.png", "image/png", "nao sou imagem".getBytes()))
                        .with(csrf()))
                .andExpect(flash().attribute("erro", "Envie a foto em JPG ou PNG."));
        assertNull(usuarios.findById(ana.getId()).orElseThrow().getFoto());
    }
}

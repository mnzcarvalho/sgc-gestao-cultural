package br.edu.aesa.sgc.documento;

import br.edu.aesa.sgc.projeto.RegraDeNegocioException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Teste unitário puro (sem Spring) do armazenamento de arquivos, numa pasta temporária. */
class ArmazenamentoDeArquivosTest {

    @TempDir
    Path raiz;

    Path pasta;
    ArmazenamentoDeArquivos armazenamento;

    @BeforeEach
    void preparar() {
        pasta = raiz.resolve("uploads");
        armazenamento = new ArmazenamentoDeArquivos(pasta.toString());
    }

    private static MockMultipartFile arquivo(String nome, String conteudo) {
        return new MockMultipartFile("arquivo", nome, "application/octet-stream", conteudo.getBytes());
    }

    private List<Path> arquivosNaPasta() throws IOException {
        try (Stream<Path> s = Files.list(pasta)) {
            return s.toList();
        }
    }

    @Test
    void arquivoVazioOuNuloEhRecusado() {
        assertThrows(RegraDeNegocioException.class, () -> armazenamento.guardar(arquivo("rg.pdf", "")));
        assertThrows(RegraDeNegocioException.class, () -> armazenamento.guardar(null));
    }

    @Test
    void nomeNuloOuSemExtensaoEhRecusado() {
        MultipartFile semNome = Mockito.mock(MultipartFile.class);
        Mockito.when(semNome.isEmpty()).thenReturn(false);
        Mockito.when(semNome.getOriginalFilename()).thenReturn(null);

        assertThrows(RegraDeNegocioException.class, () -> armazenamento.guardar(semNome));
        assertThrows(RegraDeNegocioException.class, () -> armazenamento.guardar(arquivo("", "abc")));
        assertThrows(RegraDeNegocioException.class, () -> armazenamento.guardar(arquivo("arquivo", "abc")));
    }

    @Test
    void extensaoEmMaiusculasEhAceitaEGravadaEmMinusculas() throws IOException {
        String nome = armazenamento.guardar(arquivo("evil.PDF", "conteudo"));

        assertTrue(nome.endsWith(".pdf"));
        assertEquals("conteudo", Files.readString(pasta.resolve(nome)));
    }

    @Test
    void duplaExtensaoPerigosaEhRecusadaPoisValeAUltima() throws IOException {
        assertThrows(RegraDeNegocioException.class, () -> armazenamento.guardar(arquivo("a.pdf.exe", "abc")));
        assertThrows(RegraDeNegocioException.class, () -> armazenamento.guardar(arquivo("virus.exe", "abc")));
        assertThrows(RegraDeNegocioException.class, () -> armazenamento.guardar(arquivo("pagina.html", "abc")));
        assertFalse(Files.exists(pasta) && !arquivosNaPasta().isEmpty());
    }

    @Test
    void duplaExtensaoComUltimaPermitidaEhAceitaMasGravadaComNomeAleatorio() {
        String nome = armazenamento.guardar(arquivo("a.exe.pdf", "abc"));
        assertTrue(nome.endsWith(".pdf"));
        assertFalse(nome.contains("exe"));
    }

    @Test
    void nomeComCaminhoRelativoViraUuidDentroDaPasta() throws IOException {
        String nome = armazenamento.guardar(arquivo("../../x.pdf", "abc"));

        assertFalse(nome.contains("/"));
        assertFalse(nome.contains("\\"));
        assertFalse(nome.contains(".."));
        assertTrue(nome.matches("[0-9a-f\\-]{36}\\.pdf"));
        assertEquals(1, arquivosNaPasta().size());
        assertTrue(Files.exists(pasta.resolve(nome)));
        assertFalse(Files.exists(raiz.resolve("x.pdf")));
    }

    @Test
    void nomeSoComExtensaoEhAceitoEGravadoComUuid() {
        String nome = armazenamento.guardar(arquivo(".pdf", "abc"));
        assertTrue(nome.matches("[0-9a-f\\-]{36}\\.pdf"));
    }

    @Test
    void doisEnviosDoMesmoNomeNaoSeSobrescrevem() throws IOException {
        String a = armazenamento.guardar(arquivo("rg.pdf", "um"));
        String b = armazenamento.guardar(arquivo("rg.pdf", "dois"));

        assertNotEquals(a, b);
        assertEquals("um", Files.readString(pasta.resolve(a)));
        assertEquals("dois", Files.readString(pasta.resolve(b)));
    }

    @Test
    void abrirDevolveOArquivoGravado() throws IOException {
        String nome = armazenamento.guardar(arquivo("rg.txt", "ola"));
        Resource r = armazenamento.abrir(nome);
        assertEquals("ola", new String(r.getInputStream().readAllBytes()));
    }

    @Test
    void abrirForaDaPastaOuArquivoInexistenteLancaExcecao() throws IOException {
        Files.writeString(raiz.resolve("fora.txt"), "segredo");
        Files.createDirectories(pasta);

        assertThrows(RegraDeNegocioException.class, () -> armazenamento.abrir("../fora.txt"));
        assertThrows(RegraDeNegocioException.class, () -> armazenamento.abrir("nao-existe.pdf"));
        assertThrows(RegraDeNegocioException.class, () -> armazenamento.abrir(raiz.resolve("fora.txt").toString()));
    }

    @Test
    void apagarNaoMexeEmArquivoForaDaPasta() throws IOException {
        Path fora = raiz.resolve("fora.txt");
        Files.writeString(fora, "segredo");
        Files.createDirectories(pasta);

        armazenamento.apagar("../fora.txt");
        armazenamento.apagar(fora.toString());

        assertTrue(Files.exists(fora));
        assertEquals("segredo", Files.readString(fora));
    }

    @Test
    void apagarRemoveOArquivoGravadoETolerarInexistente() {
        String nome = armazenamento.guardar(arquivo("rg.pdf", "abc"));
        Path gravado = pasta.resolve(nome);
        assertTrue(Files.exists(gravado));

        armazenamento.apagar(nome);
        assertFalse(Files.exists(gravado));
        assertDoesNotThrow(() -> armazenamento.apagar(nome));
    }
}

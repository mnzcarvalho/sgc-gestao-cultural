package br.edu.aesa.sgc.robustez;

import br.edu.aesa.sgc.TestesApoio;
import br.edu.aesa.sgc.catalogo.Opcao;
import br.edu.aesa.sgc.catalogo.OpcaoRepository;
import br.edu.aesa.sgc.documento.DocumentoRepository;
import br.edu.aesa.sgc.historico.EventoRepository;
import br.edu.aesa.sgc.projeto.Papel;
import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.projeto.ProjetoRepository;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;

import java.io.ByteArrayOutputStream;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Upload acima do limite configurado. O MockMvc não aplica o limite do servidor, então aqui sobe um Tomcat de verdade
 * (porta aleatória) com limite de 1 KB por arquivo. Não é @Transactional (o servidor roda em outra thread), por isso
 * cria e apaga os próprios dados.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = "spring.servlet.multipart.max-file-size=1KB")
class UploadAcimaDoLimiteTest {

    @LocalServerPort int porta;
    @Autowired UsuarioRepository usuarios;
    @Autowired ProjetoRepository projetos;
    @Autowired DocumentoRepository documentos;
    @Autowired EventoRepository eventos;
    @Autowired OpcaoRepository opcoes;
    @Autowired PasswordEncoder encoder;

    Usuario ana;
    Projeto projeto;
    Opcao categoria;
    boolean categoriaCriada;
    HttpClient http;
    String base;

    @BeforeEach
    void preparar() {
        long antes = opcoes.count();
        categoria = TestesApoio.categoria(opcoes, "RG");
        categoriaCriada = opcoes.count() > antes;
        ana = usuarios.save(new Usuario("Ana", "ana-upload@teste.com", encoder.encode("senha123")));
        Projeto p = new Projeto("Festival", null, null);
        p.adicionarPessoa(ana, Papel.CRIADOR);
        projeto = projetos.save(p);
        base = "http://localhost:" + porta;
        http = HttpClient.newBuilder().cookieHandler(new CookieManager())
                .followRedirects(HttpClient.Redirect.NEVER).build();
    }

    @AfterEach
    void limpar() {
        documentos.deleteAll();
        eventos.deleteAll();
        projetos.deleteById(projeto.getId());
        usuarios.deleteById(ana.getId());
        if (categoriaCriada) {
            opcoes.deleteById(categoria.getId());
        }
    }

    private HttpResponse<String> get(String caminho) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create(base + caminho)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String token(String html) {
        Matcher m = Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"|value=\"([^\"]+)\"[^>]*name=\"_csrf\"").matcher(html);
        assertTrue(m.find(), "a página não trouxe um token CSRF");
        return m.group(1) != null ? m.group(1) : m.group(2);
    }

    /** Faz o login de verdade e devolve o token CSRF da sessão já autenticada. */
    private String entrar() throws Exception {
        String csrf = token(get("/login").body());
        String corpo = "username=" + URLEncoder.encode("ana-upload@teste.com", StandardCharsets.UTF_8)
                + "&password=senha123&_csrf=" + URLEncoder.encode(csrf, StandardCharsets.UTF_8);
        var resposta = http.send(HttpRequest.newBuilder(URI.create(base + "/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(corpo)).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(302, resposta.statusCode());
        assertFalse(resposta.headers().firstValue("Location").orElse("").contains("error"), "login falhou");
        return token(get("/projetos/" + projeto.getId() + "/documentos").body());
    }

    private HttpResponse<String> enviar(String csrf, int bytes) throws Exception {
        String limite = "----sgc" + System.nanoTime();
        var corpo = new ByteArrayOutputStream();
        corpo.write(("--" + limite + "\r\nContent-Disposition: form-data; name=\"categoriaId\"\r\n\r\n" + categoria.getId() + "\r\n")
                .getBytes(StandardCharsets.UTF_8));
        corpo.write(("--" + limite + "\r\nContent-Disposition: form-data; name=\"arquivo\"; filename=\"grande.pdf\"\r\n"
                + "Content-Type: application/pdf\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        corpo.write("a".repeat(bytes).getBytes(StandardCharsets.UTF_8));
        corpo.write(("\r\n--" + limite + "--\r\n").getBytes(StandardCharsets.UTF_8));
        String pagina = "/projetos/" + projeto.getId() + "/documentos";
        return http.send(HttpRequest.newBuilder(URI.create(base + pagina))
                .header("Content-Type", "multipart/form-data; boundary=" + limite)
                .header("X-CSRF-TOKEN", csrf)
                .header("Referer", base + pagina)
                .POST(HttpRequest.BodyPublishers.ofByteArray(corpo.toByteArray())).build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void arquivoDe5KbComLimiteDe1KbVoltaParaAPaginaComAvisoENadaEhGravado() throws Exception {
        String csrf = entrar();

        var resposta = enviar(csrf, 5 * 1024);

        assertEquals(302, resposta.statusCode(), "esperava redirecionamento com aviso, veio: " + resposta.body());
        assertEquals("/projetos/" + projeto.getId() + "/documentos", resposta.headers().firstValue("Location").orElseThrow().replace(base, ""));
        assertEquals(0, documentos.count());

        var pagina = get("/projetos/" + projeto.getId() + "/documentos");
        assertEquals(200, pagina.statusCode());
        assertTrue(pagina.body().contains("grande demais"), "a página deveria mostrar o aviso de arquivo grande");
    }

    @Test
    void arquivoDentroDoLimiteEhGravado() throws Exception {
        String csrf = entrar();

        var resposta = enviar(csrf, 500);

        assertEquals(302, resposta.statusCode());
        assertEquals(1, documentos.count());
    }
}

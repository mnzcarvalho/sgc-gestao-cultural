package br.edu.aesa.sgc.documento;

import br.edu.aesa.sgc.projeto.RegraDeNegocioException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Guarda os arquivos numa pasta do servidor. O nome gravado é sempre um código aleatório (evita ataques de caminho). */
@Component
public class ArmazenamentoDeArquivos {

    private static final Set<String> EXTENSOES_PERMITIDAS =
            Set.of("pdf", "png", "jpg", "jpeg", "doc", "docx", "odt", "xls", "xlsx", "txt");

    private final Path pasta;

    public ArmazenamentoDeArquivos(@Value("${sgc.armazenamento:uploads}") String pasta) {
        this.pasta = Path.of(pasta).toAbsolutePath().normalize();
    }

    /** Valida o arquivo e o grava. Devolve o nome com que foi guardado. */
    public String guardar(MultipartFile arquivo) {
        if (arquivo == null || arquivo.isEmpty()) {
            throw new RegraDeNegocioException("Escolha um arquivo para enviar.");
        }
        String extensao = extensaoDe(arquivo.getOriginalFilename());
        if (!EXTENSOES_PERMITIDAS.contains(extensao)) {
            throw new RegraDeNegocioException("Tipo de arquivo não permitido. Use: " + String.join(", ", new java.util.TreeSet<>(EXTENSOES_PERMITIDAS)) + ".");
        }
        String nome = UUID.randomUUID() + "." + extensao;
        try {
            Files.createDirectories(pasta);
            try (InputStream in = arquivo.getInputStream()) {
                Files.copy(in, pasta.resolve(nome), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível gravar o arquivo.", e);
        }
        return nome;
    }

    /** Grava bytes já validados (ex.: foto de perfil) com a extensão dada. Devolve o nome com que foi guardado. */
    public String guardarBytes(byte[] dados, String extensao) {
        String nome = UUID.randomUUID() + "." + extensao;
        try {
            Files.createDirectories(pasta);
            Files.write(pasta.resolve(nome), dados);
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível gravar o arquivo.", e);
        }
        return nome;
    }

    /** Copia um arquivo já guardado para um nome novo (cada documento tem o seu, e apagar um não apaga o outro). */
    public String copiar(String nomeArmazenado) {
        Path origem = pasta.resolve(nomeArmazenado).normalize();
        if (!origem.startsWith(pasta) || !Files.isReadable(origem)) {
            throw new RegraDeNegocioException("O arquivo não está mais disponível.");
        }
        String nome = UUID.randomUUID() + "." + extensaoDe(nomeArmazenado);
        try {
            Files.copy(origem, pasta.resolve(nome));
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível copiar o arquivo.", e);
        }
        return nome;
    }

    public Resource abrir(String nomeArmazenado) {
        Path arquivo = pasta.resolve(nomeArmazenado).normalize();
        if (!arquivo.startsWith(pasta) || !Files.isReadable(arquivo)) {
            throw new RegraDeNegocioException("O arquivo não está mais disponível.");
        }
        return new PathResource(arquivo);
    }

    public void apagar(String nomeArmazenado) {
        try {
            Path arquivo = pasta.resolve(nomeArmazenado).normalize();
            if (arquivo.startsWith(pasta)) {
                Files.deleteIfExists(arquivo);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível apagar o arquivo.", e);
        }
    }

    private static String extensaoDe(String nomeOriginal) {
        if (nomeOriginal == null || !nomeOriginal.contains(".")) {
            return "";
        }
        return nomeOriginal.substring(nomeOriginal.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }
}

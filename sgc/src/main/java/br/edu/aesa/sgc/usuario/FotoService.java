package br.edu.aesa.sgc.usuario;

import br.edu.aesa.sgc.documento.ArmazenamentoDeArquivos;
import br.edu.aesa.sgc.projeto.Participacao;
import br.edu.aesa.sgc.projeto.ParticipacaoRepository;
import br.edu.aesa.sgc.projeto.ProjetoNaoEncontradoException;
import br.edu.aesa.sgc.projeto.RegraDeNegocioException;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Foto de perfil. A imagem enviada é sempre redesenhada pelo servidor (no máximo 512 px, JPEG ou PNG):
 * isso tira os metadados da câmera (como a localização) e garante que o arquivo guardado é só uma imagem.
 * Quem vê a foto: a própria pessoa e quem divide algum projeto com ela.
 */
@Service
@Transactional
public class FotoService {

    public static final long TAMANHO_MAXIMO = 5L * 1024 * 1024;
    static final int LADO_MAXIMO = 512;

    public record Foto(Resource arquivo, String tipo) { }

    private final UsuarioRepository usuarios;
    private final ParticipacaoRepository participacoes;
    private final ArmazenamentoDeArquivos armazenamento;

    public FotoService(UsuarioRepository usuarios, ParticipacaoRepository participacoes,
                       ArmazenamentoDeArquivos armazenamento) {
        this.usuarios = usuarios;
        this.participacoes = participacoes;
        this.armazenamento = armazenamento;
    }

    public void trocar(String emailLogado, MultipartFile arquivo) {
        if (arquivo == null || arquivo.isEmpty()) {
            throw new RegraDeNegocioException("Escolha uma imagem.");
        }
        if (arquivo.getSize() > TAMANHO_MAXIMO) {
            throw new RegraDeNegocioException("A foto pode ter no máximo 5 MB.");
        }
        byte[] dados;
        try {
            dados = arquivo.getBytes();
        } catch (IOException e) {
            throw new RegraDeNegocioException("Não foi possível ler a imagem.");
        }
        Preparada pronta = preparar(dados);
        Usuario eu = usuarios.findByEmail(emailLogado).orElseThrow();
        String antiga = eu.getFoto();
        String nova = armazenamento.guardarBytes(pronta.bytes(), pronta.extensao());
        eu.definirFoto(nova);
        if (antiga != null) {
            apagarDepoisDoCommit(antiga);
        }
    }

    public void remover(String emailLogado) {
        Usuario eu = usuarios.findByEmail(emailLogado).orElseThrow();
        String antiga = eu.getFoto();
        eu.definirFoto(null);
        if (antiga != null) {
            apagarDepoisDoCommit(antiga);
        }
    }

    @Transactional(readOnly = true)
    public Foto abrir(Long usuarioId, String emailLogado) {
        Usuario eu = usuarios.findByEmail(emailLogado).orElseThrow();
        Usuario dono = usuarios.findById(usuarioId).orElseThrow(ProjetoNaoEncontradoException::new);
        if (dono.getFoto() == null || !(dono.getId().equals(eu.getId()) || dividemProjeto(eu.getId(), dono.getId()))) {
            throw new ProjetoNaoEncontradoException();
        }
        try {
            return new Foto(armazenamento.abrir(dono.getFoto()),
                    dono.getFoto().endsWith(".png") ? "image/png" : "image/jpeg");
        } catch (RegraDeNegocioException e) {
            throw new ProjetoNaoEncontradoException();
        }
    }

    private boolean dividemProjeto(Long a, Long b) {
        Set<Long> meus = participacoes.findDoUsuario(a).stream().map(p -> p.getProjeto().getId()).collect(Collectors.toSet());
        return participacoes.findDoUsuario(b).stream().map(Participacao::getProjeto).anyMatch(p -> meus.contains(p.getId()));
    }

    record Preparada(byte[] bytes, String extensao) { }

    /** Confere que é JPEG ou PNG de verdade, endireita a foto do celular e reduz para no máximo 512 px. */
    static Preparada preparar(byte[] dados) {
        boolean png = dados.length > 8 && (dados[0] & 0xFF) == 0x89 && dados[1] == 'P' && dados[2] == 'N' && dados[3] == 'G';
        boolean jpeg = dados.length > 3 && (dados[0] & 0xFF) == 0xFF && (dados[1] & 0xFF) == 0xD8 && (dados[2] & 0xFF) == 0xFF;
        if (!png && !jpeg) {
            throw new RegraDeNegocioException("Envie a foto em JPG ou PNG.");
        }
        BufferedImage original;
        try {
            original = ImageIO.read(new ByteArrayInputStream(dados));
        } catch (IOException | RuntimeException e) {
            original = null;
        }
        if (original == null || original.getWidth() < 1 || original.getHeight() < 1) {
            throw new RegraDeNegocioException("Não foi possível abrir a imagem. Tente outro arquivo JPG ou PNG.");
        }
        if (jpeg) {
            original = endireitar(original, orientacaoExif(dados));
        }
        double escala = Math.min(1.0, (double) LADO_MAXIMO / Math.max(original.getWidth(), original.getHeight()));
        int w = Math.max(1, (int) Math.round(original.getWidth() * escala));
        int h = Math.max(1, (int) Math.round(original.getHeight() * escala));
        boolean transparente = png && original.getColorModel().hasAlpha();
        BufferedImage saida = new BufferedImage(w, h, transparente ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        Graphics2D g = saida.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            if (!transparente) {
                g.setColor(java.awt.Color.WHITE);
                g.fillRect(0, 0, w, h);
            }
            g.drawImage(original, 0, 0, w, h, null);
        } finally {
            g.dispose();
        }
        String extensao = transparente ? "png" : "jpg";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            if (!ImageIO.write(saida, transparente ? "png" : "jpeg", out)) {
                throw new RegraDeNegocioException("Não foi possível salvar a imagem.");
            }
        } catch (IOException e) {
            throw new RegraDeNegocioException("Não foi possível salvar a imagem.");
        }
        return new Preparada(out.toByteArray(), extensao);
    }

    /** Gira ou espelha conforme a etiqueta de orientação que o celular grava (1 a 8). */
    private static BufferedImage endireitar(BufferedImage img, int orientacao) {
        if (orientacao < 2 || orientacao > 8) {
            return img;
        }
        int w = img.getWidth();
        int h = img.getHeight();
        boolean troca = orientacao >= 5;
        AffineTransform t = new AffineTransform();
        switch (orientacao) {
            case 2 -> { t.translate(w, 0); t.scale(-1, 1); }
            case 3 -> { t.translate(w, h); t.rotate(Math.PI); }
            case 4 -> { t.translate(0, h); t.scale(1, -1); }
            case 5 -> { t.rotate(Math.PI / 2); t.scale(1, -1); }
            case 6 -> { t.translate(h, 0); t.rotate(Math.PI / 2); }
            case 7 -> { t.scale(-1, 1); t.translate(-h, 0); t.translate(0, w); t.rotate(3 * Math.PI / 2); }
            case 8 -> { t.translate(0, w); t.rotate(3 * Math.PI / 2); }
            default -> { }
        }
        BufferedImage saida = new BufferedImage(troca ? h : w, troca ? w : h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = saida.createGraphics();
        try {
            g.drawImage(img, t, null);
        } finally {
            g.dispose();
        }
        return saida;
    }

    /** Lê a orientação (etiqueta 0x0112) do bloco EXIF de um JPEG. 1 = normal ou sem etiqueta. */
    static int orientacaoExif(byte[] d) {
        try {
            int i = 2;
            while (i + 4 < d.length && (d[i] & 0xFF) == 0xFF) {
                int marcador = d[i + 1] & 0xFF;
                int tamanho = ((d[i + 2] & 0xFF) << 8) | (d[i + 3] & 0xFF);
                if (marcador == 0xDA) {
                    return 1;   // começou a imagem; não há EXIF
                }
                if (marcador == 0xE1 && i + 10 < d.length && d[i + 4] == 'E' && d[i + 5] == 'x' && d[i + 6] == 'i' && d[i + 7] == 'f') {
                    int tiff = i + 10;
                    boolean little = d[tiff] == 'I';
                    int ifd = tiff + ler(d, tiff + 4, 4, little);
                    int entradas = ler(d, ifd, 2, little);
                    for (int k = 0; k < entradas; k++) {
                        int e = ifd + 2 + k * 12;
                        if (ler(d, e, 2, little) == 0x0112) {
                            return ler(d, e + 8, 2, little);
                        }
                    }
                    return 1;
                }
                i += 2 + tamanho;
            }
        } catch (ArrayIndexOutOfBoundsException e) {
            return 1;
        }
        return 1;
    }

    private static int ler(byte[] d, int pos, int bytes, boolean little) {
        int v = 0;
        for (int k = 0; k < bytes; k++) {
            int b = d[pos + (little ? bytes - 1 - k : k)] & 0xFF;
            v = (v << 8) | b;
        }
        return v;
    }

    private void apagarDepoisDoCommit(String nome) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    armazenamento.apagar(nome);
                }
            });
        } else {
            armazenamento.apagar(nome);
        }
    }
}

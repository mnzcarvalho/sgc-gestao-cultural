package br.edu.aesa.sgc.usuario;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Confirmação do e-mail do cadastro:
 * gera um token aleatório, guarda só o hash, envia o link e, quando a pessoa abre o link, libera o login.
 */
@Service
@Transactional
public class ConfirmacaoEmailService {

    /** Por quanto tempo o link vale. */
    static final Duration VALIDADE = Duration.ofHours(24);
    /** Intervalo mínimo entre dois reenvios para a mesma conta (evita usar o site para bombardear uma caixa). */
    static final Duration INTERVALO_REENVIO = Duration.ofSeconds(60);

    public enum Resultado { CONFIRMADO, EXPIRADO, INVALIDO }

    private static final Logger log = LoggerFactory.getLogger(ConfirmacaoEmailService.class);
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private final TokenConfirmacaoRepository tokens;
    private final UsuarioRepository usuarios;
    private final Correio correio;
    private final Clock relogio;

    public ConfirmacaoEmailService(TokenConfirmacaoRepository tokens, UsuarioRepository usuarios,
                                   Correio correio, Clock relogio) {
        this.tokens = tokens;
        this.usuarios = usuarios;
        this.correio = correio;
        this.relogio = relogio;
    }

    /**
     * Cria um link novo (os anteriores deixam de valer) e manda para o e-mail da pessoa.
     * @param enderecoDoSite início do endereço do site, por exemplo https://sgc.exemplo.com
     */
    public void enviarLink(Usuario usuario, String enderecoDoSite) {
        tokens.apagarDoUsuario(usuario.getId());
        String token = novoToken();
        Instant agora = relogio.instant();
        tokens.save(new TokenConfirmacao(usuario, hash(token), agora, agora.plus(VALIDADE)));

        String link = enderecoDoSite + "/cadastro/confirmar?token=" + token;
        String texto = """
                Olá, %s!

                Para ativar sua conta no SGC - Sistema de Gestão Cultural, abra o link abaixo:

                %s

                O link vale por 24 horas. Se você não fez esse cadastro, ignore este e-mail.
                """.formatted(usuario.getNome(), link);
        try {
            correio.enviar(usuario.getEmail(), "Confirme seu cadastro no SGC", texto);
        } catch (RuntimeException e) {
            // a conta continua criada: a pessoa pode pedir o reenvio na tela de confirmação
            log.error("Não foi possível enviar o e-mail de confirmação para a conta {}: {}", usuario.getId(), e.getMessage());
        }
    }

    /** Abre o link: confere o token e libera a conta. Um link só funciona uma vez. */
    public Resultado confirmar(String token) {
        if (token == null || token.isBlank() || token.length() > 100) {
            return Resultado.INVALIDO;
        }
        var encontrado = tokens.findByTokenHash(hash(token.trim()));
        if (encontrado.isEmpty()) {
            return Resultado.INVALIDO;
        }
        TokenConfirmacao t = encontrado.get();
        if (t.expirado(relogio.instant())) {
            tokens.delete(t);
            return Resultado.EXPIRADO;
        }
        Usuario usuario = t.getUsuario();
        usuario.confirmarEmail();
        tokens.apagarDoUsuario(usuario.getId());
        return Resultado.CONFIRMADO;
    }

    /**
     * Pede um link novo. A resposta para quem pediu é sempre a mesma, exista a conta ou não,
     * para a tela não servir de consulta de quais e-mails estão cadastrados.
     */
    public void reenviar(String email, String enderecoDoSite) {
        if (email == null) {
            return;
        }
        usuarios.findByEmail(email.trim().toLowerCase())
                .filter(u -> !u.isEmailConfirmado())
                .filter(u -> tokens.findFirstByUsuarioIdOrderByCriadoEmDesc(u.getId())
                        .map(t -> t.getCriadoEm().plus(INTERVALO_REENVIO).isBefore(relogio.instant()))
                        .orElse(true))
                .ifPresent(u -> enviarLink(u, enderecoDoSite));
    }

    /** 32 bytes aleatórios (256 bits) em texto que pode ir num endereço. */
    private static String novoToken() {
        byte[] bytes = new byte[32];
        ALEATORIO.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String token) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(h);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}

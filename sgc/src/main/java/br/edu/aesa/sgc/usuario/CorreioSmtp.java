package br.edu.aesa.sgc.usuario;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Component;

import java.util.Properties;

/**
 * Envia pelo servidor SMTP configurado no .env (SGC_SMTP_HOST, SGC_SMTP_USUARIO, SGC_SMTP_SENHA...).
 * Sem SGC_SMTP_HOST, nada sai do computador: o e-mail é escrito no console do servidor,
 * para dar para testar o cadastro em desenvolvimento.
 */
@Component
public class CorreioSmtp implements Correio {

    private static final Logger log = LoggerFactory.getLogger(CorreioSmtp.class);

    private final JavaMailSenderImpl remetente;
    private final String de;

    public CorreioSmtp(@Value("${SGC_SMTP_HOST:}") String host,
                       @Value("${SGC_SMTP_PORTA:587}") int porta,
                       @Value("${SGC_SMTP_USUARIO:}") String usuario,
                       @Value("${SGC_SMTP_SENHA:}") String senha,
                       @Value("${SGC_EMAIL_REMETENTE:}") String de) {
        this.de = de.isBlank() ? usuario : de;
        if (host.isBlank()) {
            this.remetente = null;
            log.warn("SMTP não configurado (SGC_SMTP_HOST): os e-mails serão mostrados no console, não enviados.");
            return;
        }
        remetente = new JavaMailSenderImpl();
        remetente.setHost(host);
        remetente.setPort(porta);
        remetente.setUsername(usuario);
        remetente.setPassword(senha);
        remetente.setDefaultEncoding("UTF-8");
        Properties p = remetente.getJavaMailProperties();
        p.put("mail.smtp.auth", String.valueOf(!usuario.isBlank()));
        p.put("mail.smtp.starttls.enable", "true");      // canal criptografado (porta 587)
        p.put("mail.smtp.connectiontimeout", "10000");
        p.put("mail.smtp.timeout", "10000");
        p.put("mail.smtp.writetimeout", "10000");
    }

    @Override
    public void enviar(String para, String assunto, String texto) {
        if (remetente == null) {
            log.info("\n===== E-MAIL (não enviado: SMTP não configurado) =====\nPara: {}\nAssunto: {}\n\n{}\n======================================================",
                    para, assunto, texto);
            return;
        }
        SimpleMailMessage msg = new SimpleMailMessage();
        if (!de.isBlank()) {
            msg.setFrom(de);
        }
        msg.setTo(para);
        msg.setSubject(assunto);
        msg.setText(texto);
        remetente.send(msg);
    }
}

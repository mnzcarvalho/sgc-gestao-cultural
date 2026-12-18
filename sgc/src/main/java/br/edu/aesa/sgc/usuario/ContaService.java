package br.edu.aesa.sgc.usuario;

import br.edu.aesa.sgc.projeto.RegraDeNegocioException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Dados da própria conta: nome e senha. O e-mail não muda (é o login). */
@Service
@Transactional
public class ContaService {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final LoginLembradoRepository loginsLembrados;

    public ContaService(UsuarioRepository usuarios, PasswordEncoder encoder, LoginLembradoRepository loginsLembrados) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.loginsLembrados = loginsLembrados;
    }

    @Transactional(readOnly = true)
    public Usuario buscar(String emailLogado) {
        return usuarios.findByEmail(emailLogado).orElseThrow();
    }

    public void alterarNome(String emailLogado, String novoNome) {
        String nome = novoNome == null ? "" : novoNome.trim();
        if (nome.isEmpty()) {
            throw new RegraDeNegocioException("Informe seu nome.");
        }
        if (nome.length() > 255) {
            throw new RegraDeNegocioException("O nome é grande demais.");
        }
        buscar(emailLogado).alterarNome(nome);
    }

    /** Mini currículo e portfólio que aparecem na ficha técnica dos projetos. */
    public void alterarPerfil(String emailLogado, String miniCurriculo, String linkPortfolio) {
        String mini = miniCurriculo == null || miniCurriculo.isBlank() ? null : miniCurriculo.strip();
        String link = linkPortfolio == null || linkPortfolio.isBlank() ? null : linkPortfolio.strip();
        if (mini != null && mini.length() > 1000) {
            throw new RegraDeNegocioException("O mini currículo pode ter no máximo 1.000 caracteres.");
        }
        if (link != null && (link.length() > 300 || !link.matches("^https?://\\S+$"))) {
            throw new RegraDeNegocioException("O link precisa começar com http:// ou https:// (até 300 caracteres).");
        }
        buscar(emailLogado).definirPerfil(mini, link);
    }

    public void alterarSenha(String emailLogado, String senhaAtual, String novaSenha, String confirmacao) {
        Usuario usuario = buscar(emailLogado);
        if (senhaAtual == null || !encoder.matches(senhaAtual, usuario.getSenhaHash())) {
            throw new RegraDeNegocioException("A senha atual está incorreta.");
        }
        if (novaSenha == null || novaSenha.length() < 6) {
            throw new RegraDeNegocioException("A nova senha precisa ter pelo menos 6 caracteres.");
        }
        if (!novaSenha.equals(confirmacao)) {
            throw new RegraDeNegocioException("A confirmação não é igual à nova senha.");
        }
        usuario.alterarSenhaHash(encoder.encode(novaSenha));
        // quem trocou a senha por desconfiar de alguém: os navegadores com "Manter-me conectado" precisam entrar de novo
        loginsLembrados.apagarDoEmail(usuario.getEmail());
    }
}

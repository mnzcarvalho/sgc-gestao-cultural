package br.edu.aesa.sgc.usuario;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UsuarioService {

    private final UsuarioRepository repository;
    private final PasswordEncoder encoder;

    public UsuarioService(UsuarioRepository repository, PasswordEncoder encoder) {
        this.repository = repository;
        this.encoder = encoder;
    }

    /**
     * Cria a conta. O e-mail é guardado em minúsculas e a senha só é salva criptografada.
     * A conta nasce esperando a confirmação do e-mail: o login só funciona depois do link.
     */
    public Usuario cadastrar(CadastroForm form) {
        String email = form.email().trim().toLowerCase();
        repository.findByEmail(email).ifPresent(existente -> {
            throw new EmailJaCadastradoException(!existente.isEmailConfirmado());
        });
        Usuario novo = new Usuario(form.nome().trim(), email, encoder.encode(form.senha()));
        novo.aguardarConfirmacaoDeEmail();
        try {
            return repository.saveAndFlush(novo);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            throw new EmailJaCadastradoException();   // dois cadastros ao mesmo tempo com o mesmo e-mail
        }
    }
}

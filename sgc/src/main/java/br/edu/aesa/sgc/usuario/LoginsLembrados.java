package br.edu.aesa.sgc.usuario;

import org.springframework.security.web.authentication.rememberme.PersistentRememberMeToken;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;

/**
 * Onde o Spring Security guarda os logins de "Manter-me conectado": na tabela logins_lembrados,
 * criada pelo Hibernate como as demais (a versão pronta do Spring exige criar a tabela à mão).
 */
@Component
@Transactional
public class LoginsLembrados implements PersistentTokenRepository {

    private final LoginLembradoRepository repositorio;

    public LoginsLembrados(LoginLembradoRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public void createNewToken(PersistentRememberMeToken t) {
        repositorio.save(new LoginLembrado(t.getSeries(), t.getUsername(), t.getTokenValue(), t.getDate().toInstant()));
    }

    @Override
    public void updateToken(String serie, String token, Date ultimoUso) {
        repositorio.findById(serie).ifPresent(l -> l.renovar(token, ultimoUso.toInstant()));
    }

    @Override
    @Transactional(readOnly = true)
    public PersistentRememberMeToken getTokenForSeries(String serie) {
        return repositorio.findById(serie)
                .map(l -> new PersistentRememberMeToken(l.getEmail(), l.getSerie(), l.getToken(), Date.from(l.getUltimoUso())))
                .orElse(null);
    }

    /** Sair do sistema, trocar a senha ou suspeita de cookie roubado: desconecta todos os navegadores da pessoa. */
    @Override
    public void removeUserTokens(String email) {
        repositorio.apagarDoEmail(email);
    }
}

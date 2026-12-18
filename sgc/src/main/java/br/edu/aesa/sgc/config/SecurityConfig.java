package br.edu.aesa.sgc.config;

import br.edu.aesa.sgc.usuario.LoginsLembrados;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.ExceptionMappingAuthenticationFailureHandler;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@Configuration
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Ensina o Spring a achar o usuário pelo e-mail ao fazer login. Conta sem e-mail confirmado fica "desativada". */
    @Bean
    UserDetailsService userDetailsService(UsuarioRepository repository) {
        // o cadastro guarda o e-mail em minúsculas; quem digita "Ana@Gmail.com" no celular também deve entrar
        return email -> repository.findByEmail(email == null ? "" : email.trim().toLowerCase())
                .map(u -> User.withUsername(u.getEmail())
                        .password(u.getSenhaHash())
                        .authorities(List.of())
                        .disabled(!u.isEmailConfirmado())
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado"));
    }

    /**
     * Login com e-mail e senha. Por padrão o Spring avisa que a conta está desativada antes de olhar a senha;
     * aqui a senha é conferida primeiro, então só quem sabe a senha descobre que falta confirmar o e-mail.
     */
    @Bean
    DaoAuthenticationProvider autenticacao(UserDetailsService usuarios, PasswordEncoder encoder) {
        var provider = new DaoAuthenticationProvider(encoder);
        provider.setUserDetailsService(usuarios);
        provider.setPreAuthenticationChecks(u -> { });
        provider.setPostAuthenticationChecks(u -> {
            if (!u.isEnabled()) {
                throw new DisabledException("E-mail ainda não confirmado");
            }
        });
        return provider;
    }

    /** "Manter-me conectado" vale por 30 dias sem uso; cada visita troca o token e recomeça a contagem. */
    static final Duration LEMBRAR_POR = Duration.ofDays(30);

    @Bean
    SecurityFilterChain filtros(HttpSecurity http, LoginsLembrados loginsLembrados,
                                UserDetailsService usuarios) throws Exception {
        var falhaNoLogin = new ExceptionMappingAuthenticationFailureHandler();
        falhaNoLogin.setDefaultFailureUrl("/login?error");
        falhaNoLogin.setExceptionMappings(Map.of(DisabledException.class.getName(), "/login?pendente"));

        http
            .authorizeHttpRequests(a -> a
                .requestMatchers("/login", "/cadastro", "/cadastro/**", "/inicio", "/sobre",
                        "/css/**", "/js/**", "/img/**", "/error").permitAll()
                .anyRequest().authenticated())
            .formLogin(f -> f.loginPage("/login").defaultSuccessUrl("/", true).failureHandler(falhaNoLogin))
            // caixa "Manter-me conectado": cookie com série e token aleatórios, guardados no banco
            // (não leva senha nem e-mail); sair do sistema apaga os logins lembrados da pessoa
            .rememberMe(r -> r
                .tokenRepository(loginsLembrados)
                .userDetailsService(usuarios)
                .rememberMeParameter("lembrar")
                .rememberMeCookieName("sgc-lembrar")
                .tokenValiditySeconds((int) LEMBRAR_POR.toSeconds()))
            // visitante sem conta que abre o endereço do site vê a apresentação; as demais páginas pedem login
            .exceptionHandling(e -> {
                var apresentacao = new LoginUrlAuthenticationEntryPoint("/inicio");
                var login = new LoginUrlAuthenticationEntryPoint("/login");
                e.authenticationEntryPoint((request, response, erro) -> {
                    String caminho = request.getRequestURI().substring(request.getContextPath().length());
                    ("/".equals(caminho) || caminho.isEmpty() ? apresentacao : login).commence(request, response, erro);
                });
            })
            .logout(l -> l.logoutSuccessUrl("/login?logout").deleteCookies("JSESSIONID", "sgc-lembrar"));
        return http.build();
    }
}

package br.edu.aesa.sgc.config;

import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;

import java.util.List;

@Configuration
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Ensina o Spring a achar o usuário pelo e-mail ao fazer login. */
    @Bean
    UserDetailsService userDetailsService(UsuarioRepository repository) {
        // o cadastro guarda o e-mail em minúsculas; quem digita "Ana@Gmail.com" no celular também deve entrar
        return email -> repository.findByEmail(email == null ? "" : email.trim().toLowerCase())
                .map(u -> new User(u.getEmail(), u.getSenhaHash(), List.of()))
                .orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado"));
    }

    @Bean
    SecurityFilterChain filtros(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(a -> a
                .requestMatchers("/login", "/cadastro", "/inicio", "/sobre",
                        "/css/**", "/js/**", "/img/**", "/error").permitAll()
                .anyRequest().authenticated())
            .formLogin(f -> f.loginPage("/login").defaultSuccessUrl("/", true))
            // visitante sem conta que abre o endereço do site vê a apresentação; as demais páginas pedem login
            .exceptionHandling(e -> {
                var apresentacao = new LoginUrlAuthenticationEntryPoint("/inicio");
                var login = new LoginUrlAuthenticationEntryPoint("/login");
                e.authenticationEntryPoint((request, response, erro) -> {
                    String caminho = request.getRequestURI().substring(request.getContextPath().length());
                    ("/".equals(caminho) || caminho.isEmpty() ? apresentacao : login).commence(request, response, erro);
                });
            })
            .logout(l -> l.logoutSuccessUrl("/login?logout"));
        return http.build();
    }
}

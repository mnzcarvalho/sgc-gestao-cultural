package br.edu.aesa.sgc.config;

import br.edu.aesa.sgc.chat.ChatService;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Dados que o menu lateral mostra em todas as telas (nome e inicial de quem está logado). */
@ControllerAdvice
public class DadosGlobais {

    private final UsuarioRepository usuarios;
    private final ChatService chat;

    public DadosGlobais(UsuarioRepository usuarios, ChatService chat) {
        this.usuarios = usuarios;
        this.chat = chat;
    }

    @ModelAttribute("nomeLogado")
    public String nomeLogado(Authentication auth) {
        if (auth == null) {
            return null;
        }
        return usuarios.findByEmail(auth.getName()).map(u -> u.getNome()).orElse(auth.getName());
    }

    /** Endereço da foto de quem está logado, ou nulo (aí o menu mostra a inicial). */
    @ModelAttribute("fotoLogado")
    public String fotoLogado(Authentication auth) {
        if (auth == null) {
            return null;
        }
        return usuarios.findByEmail(auth.getName()).map(u -> u.getFotoUrl()).orElse(null);
    }

    /** Mensagens do chat que a pessoa ainda não leu (o número ao lado de "Chat" no menu). */
    @ModelAttribute("chatNaoLidas")
    public Long chatNaoLidas(Authentication auth) {
        if (auth == null || auth instanceof AnonymousAuthenticationToken) {
            return 0L;
        }
        return chat.totalNaoLidas(auth.getName());
    }

    @ModelAttribute("inicialLogado")
    public String inicialLogado(Authentication auth) {
        String nome = nomeLogado(auth);
        return nome == null || nome.isBlank() ? "?" : nome.substring(0, 1).toUpperCase();
    }
}

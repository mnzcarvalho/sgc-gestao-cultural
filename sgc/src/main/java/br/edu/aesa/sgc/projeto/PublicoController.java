package br.edu.aesa.sgc.projeto;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Páginas abertas para quem visita o site sem conta: apresentação e "Sobre". */
@Controller
public class PublicoController {

    @GetMapping("/inicio")
    public String inicio(Authentication auth, Model model) {
        model.addAttribute("logado", logado(auth));
        return "inicio";
    }

    @GetMapping("/sobre")
    public String sobre(Authentication auth, Model model) {
        model.addAttribute("logado", logado(auth));
        return "sobre";
    }

    private static boolean logado(Authentication auth) {
        return auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken);
    }
}

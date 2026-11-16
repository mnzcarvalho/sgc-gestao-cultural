package br.edu.aesa.sgc.projeto;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    private final ProjetoService projetos;

    public HomeController(ProjetoService projetos) {
        this.projetos = projetos;
    }

    @GetMapping("/")
    public String home(Authentication auth, Model model) {
        model.addAttribute("projetos", projetos.listarDoUsuario(auth.getName()));
        return "home";
    }
}

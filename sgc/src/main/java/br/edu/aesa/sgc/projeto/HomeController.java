package br.edu.aesa.sgc.projeto;

import br.edu.aesa.sgc.alerta.AlertaService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    private final ProjetoService projetos;
    private final AlertaService alertas;

    public HomeController(ProjetoService projetos, AlertaService alertas) {
        this.projetos = projetos;
        this.alertas = alertas;
    }

    @GetMapping("/")
    public String home(Authentication auth, Model model) {
        model.addAttribute("projetos", projetos.listarDoUsuario(auth.getName()));
        model.addAttribute("alertas", alertas.alertasDe(auth.getName()));
        return "home";
    }
}

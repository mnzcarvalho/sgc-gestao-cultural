package br.edu.aesa.sgc.historico;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HistoricoController {

    private final HistoricoService service;

    public HistoricoController(HistoricoService service) {
        this.service = service;
    }

    @GetMapping("/historico")
    public String historico(Authentication auth, Model model) {
        model.addAttribute("eventos", service.recentes(auth.getName()));
        return "historico";
    }
}

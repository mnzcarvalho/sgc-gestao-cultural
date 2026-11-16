package br.edu.aesa.sgc.projeto;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PessoaController {

    private final PessoaService service;

    public PessoaController(PessoaService service) {
        this.service = service;
    }

    @GetMapping("/pessoas")
    public String lista(Authentication auth, Model model) {
        model.addAttribute("colegas", service.listarColegas(auth.getName()));
        return "pessoas";
    }
}

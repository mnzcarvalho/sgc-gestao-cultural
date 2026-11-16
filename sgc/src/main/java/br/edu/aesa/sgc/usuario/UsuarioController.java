package br.edu.aesa.sgc.usuario;

import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
public class UsuarioController {

    private final UsuarioService service;

    public UsuarioController(UsuarioService service) {
        this.service = service;
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/cadastro")
    public String formulario(Model model) {
        model.addAttribute("cadastroForm", new CadastroForm("", "", ""));
        return "cadastro";
    }

    @PostMapping("/cadastro")
    public String cadastrar(@Valid @ModelAttribute CadastroForm cadastroForm, BindingResult erros) {
        if (erros.hasErrors()) {
            return "cadastro";
        }
        try {
            service.cadastrar(cadastroForm);
        } catch (EmailJaCadastradoException e) {
            erros.rejectValue("email", "duplicado", e.getMessage());
            return "cadastro";
        }
        return "redirect:/login?cadastrado";
    }
}

package br.edu.aesa.sgc.usuario;

import br.edu.aesa.sgc.projeto.RegraDeNegocioException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ContaController {

    private final ContaService service;

    public ContaController(ContaService service) {
        this.service = service;
    }

    @GetMapping("/conta")
    public String conta(Authentication auth, Model model) {
        model.addAttribute("usuario", service.buscar(auth.getName()));
        return "conta";
    }

    @PostMapping("/conta/nome")
    public String nome(@RequestParam String nome, Authentication auth, RedirectAttributes flash) {
        try {
            service.alterarNome(auth.getName(), nome);
            flash.addFlashAttribute("msg", "Nome atualizado.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/conta";
    }

    @PostMapping("/conta/perfil")
    public String perfil(@RequestParam(required = false) String miniCurriculo,
                         @RequestParam(required = false) String linkPortfolio,
                         Authentication auth, RedirectAttributes flash) {
        try {
            service.alterarPerfil(auth.getName(), miniCurriculo, linkPortfolio);
            flash.addFlashAttribute("msg", "Perfil profissional atualizado.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/conta";
    }

    @PostMapping("/conta/senha")
    public String senha(@RequestParam String senhaAtual, @RequestParam String novaSenha,
                        @RequestParam String confirmacao, Authentication auth, RedirectAttributes flash) {
        try {
            service.alterarSenha(auth.getName(), senhaAtual, novaSenha, confirmacao);
            flash.addFlashAttribute("msg", "Senha alterada.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/conta";
    }
}

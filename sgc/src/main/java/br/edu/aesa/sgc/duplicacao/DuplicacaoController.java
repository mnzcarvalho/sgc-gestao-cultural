package br.edu.aesa.sgc.duplicacao;

import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.projeto.RegraDeNegocioException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class DuplicacaoController {

    private final DuplicacaoService service;

    public DuplicacaoController(DuplicacaoService service) {
        this.service = service;
    }

    @GetMapping("/projetos/{id}/duplicar")
    public String formulario(@PathVariable Long id, Authentication auth, Model model) {
        Projeto origem = service.origem(id, auth.getName());
        model.addAttribute("projeto", origem);
        model.addAttribute("nomeSugerido", "Cópia de " + origem.getNome());
        return "duplicar";
    }

    @PostMapping("/projetos/{id}/duplicar")
    public String duplicar(@PathVariable Long id, @RequestParam String nome,
                           @RequestParam(defaultValue = "false") boolean copiarEquipe,
                           @RequestParam(defaultValue = "false") boolean copiarEditais,
                           Authentication auth, RedirectAttributes flash) {
        try {
            Projeto copia = service.duplicar(id, nome, copiarEquipe, copiarEditais, auth.getName());
            flash.addFlashAttribute("msg", "Projeto duplicado. Ajuste o prazo e os detalhes da cópia.");
            return "redirect:/projetos/" + copia.getId();
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
            return "redirect:/projetos/" + id + "/duplicar";
        }
    }
}

package br.edu.aesa.sgc.projeto;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class EquipeController {

    private final EquipeService equipe;

    public EquipeController(EquipeService equipe) {
        this.equipe = equipe;
    }

    @PostMapping("/projetos/{id}/equipe")
    public String adicionar(@PathVariable Long id, @RequestParam String email, @RequestParam Papel papel,
                            Authentication auth, RedirectAttributes flash) {
        try {
            equipe.adicionar(id, email, papel, auth.getName());
            flash.addFlashAttribute("msg", "Pessoa adicionada à equipe.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/projetos/" + id;
    }

    @PostMapping("/projetos/{id}/equipe/{participacaoId}/remover")
    public String remover(@PathVariable Long id, @PathVariable Long participacaoId,
                          Authentication auth, RedirectAttributes flash) {
        try {
            equipe.removerPapel(id, participacaoId, auth.getName());
            flash.addFlashAttribute("msg", "Papel removido.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/projetos/" + id;
    }
}

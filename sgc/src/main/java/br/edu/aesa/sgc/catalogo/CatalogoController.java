package br.edu.aesa.sgc.catalogo;

import br.edu.aesa.sgc.projeto.RegraDeNegocioException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Criar, renomear e apagar funções e categorias de documento (tudo na página Pessoas). */
@Controller
public class CatalogoController {

    private final CatalogoService service;

    public CatalogoController(CatalogoService service) {
        this.service = service;
    }

    @PostMapping("/catalogo")
    public String criar(@RequestParam TipoOpcao tipo, @RequestParam String nome,
                        Authentication auth, RedirectAttributes flash) {
        try {
            service.criar(tipo, nome, auth.getName());
            flash.addFlashAttribute("msg", "Adicionado.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/pessoas";
    }

    @PostMapping("/catalogo/{id}/renomear")
    public String renomear(@PathVariable Long id, @RequestParam String nome,
                           Authentication auth, RedirectAttributes flash) {
        try {
            service.renomear(id, nome, auth.getName());
            flash.addFlashAttribute("msg", "Nome atualizado.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/pessoas";
    }

    @PostMapping("/catalogo/{id}/excluir")
    public String excluir(@PathVariable Long id, Authentication auth, RedirectAttributes flash) {
        try {
            service.excluir(id, auth.getName());
            flash.addFlashAttribute("msg", "Apagado.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/pessoas";
    }
}

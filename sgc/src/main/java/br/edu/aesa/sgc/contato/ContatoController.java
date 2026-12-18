package br.edu.aesa.sgc.contato;

import br.edu.aesa.sgc.projeto.RegraDeNegocioException;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Agenda particular: pessoas sem login que só o dono vê. */
@Controller
public class ContatoController {

    private final ContatoService service;

    public ContatoController(ContatoService service) {
        this.service = service;
    }

    @GetMapping("/contatos/novo")
    public String novo(Model model) {
        model.addAttribute("contatoForm", ContatoForm.vazio());
        preparar(model, "Novo perfil", "/contatos");
        return "contato-form";
    }

    @PostMapping("/contatos")
    public String criar(@Valid @ModelAttribute ContatoForm contatoForm, BindingResult erros,
                        Authentication auth, Model model, RedirectAttributes flash) {
        if (erros.hasErrors()) {
            preparar(model, "Novo perfil", "/contatos");
            return "contato-form";
        }
        service.criar(contatoForm, auth.getName());
        flash.addFlashAttribute("msg", "Perfil criado.");
        return "redirect:/pessoas";
    }

    @GetMapping("/contatos/{id}/editar")
    public String editar(@PathVariable Long id, Authentication auth, Model model) {
        model.addAttribute("contatoForm", ContatoForm.de(service.buscar(id, auth.getName())));
        preparar(model, "Editar perfil", "/contatos/" + id);
        model.addAttribute("contatoId", id);
        return "contato-form";
    }

    @PostMapping("/contatos/{id}")
    public String salvar(@PathVariable Long id, @Valid @ModelAttribute ContatoForm contatoForm, BindingResult erros,
                         Authentication auth, Model model, RedirectAttributes flash) {
        if (erros.hasErrors()) {
            service.buscar(id, auth.getName());
            preparar(model, "Editar perfil", "/contatos/" + id);
            model.addAttribute("contatoId", id);
            return "contato-form";
        }
        service.editar(id, contatoForm, auth.getName());
        flash.addFlashAttribute("msg", "Dados atualizados.");
        return "redirect:/pessoas/perfil/" + id;
    }

    @PostMapping("/contatos/{id}/excluir")
    public String excluir(@PathVariable Long id, Authentication auth, RedirectAttributes flash) {
        try {
            service.excluir(id, auth.getName());
            flash.addFlashAttribute("msg", "Perfil apagado.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/pessoas";
    }

    private void preparar(Model model, String titulo, String acao) {
        model.addAttribute("titulo", titulo);
        model.addAttribute("acao", acao);
    }
}

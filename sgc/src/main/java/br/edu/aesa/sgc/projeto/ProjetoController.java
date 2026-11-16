package br.edu.aesa.sgc.projeto;

import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
public class ProjetoController {

    private final ProjetoService service;

    public ProjetoController(ProjetoService service) {
        this.service = service;
    }

    /** Lista só os projetos em que a pessoa logada participa. */
    @GetMapping("/projetos")
    public String lista(Authentication auth, Model model) {
        model.addAttribute("projetos", service.listarDoUsuario(auth.getName()));
        return "projetos";
    }

    @GetMapping("/projetos/novo")
    public String novo(Model model) {
        model.addAttribute("projetoForm", ProjetoForm.vazio());
        model.addAttribute("acao", "/projetos");
        model.addAttribute("titulo", "Novo projeto");
        return "projeto-form";
    }

    @PostMapping("/projetos")
    public String criar(@Valid @ModelAttribute ProjetoForm projetoForm, BindingResult erros,
                        Authentication auth, Model model) {
        if (erros.hasErrors()) {
            model.addAttribute("acao", "/projetos");
            model.addAttribute("titulo", "Novo projeto");
            return "projeto-form";
        }
        Projeto projeto = service.criar(projetoForm, auth.getName());
        return "redirect:/projetos/" + projeto.getId();
    }

    @GetMapping("/projetos/{id}")
    public String detalhe(@PathVariable Long id, Authentication auth, Model model) {
        Projeto projeto = service.buscar(id, auth.getName());
        model.addAttribute("projeto", projeto);
        model.addAttribute("podeEditar", service.podeEditar(projeto, auth.getName()));
        model.addAttribute("gestor", service.ehGestor(projeto, auth.getName()));
        return "projeto";
    }

    @GetMapping("/projetos/{id}/editar")
    public String editar(@PathVariable Long id, Authentication auth, Model model) {
        Projeto projeto = service.buscar(id, auth.getName());
        if (!service.podeEditar(projeto, auth.getName())) {
            throw new SemPermissaoException("Só o criador do projeto pode editá-lo.");
        }
        model.addAttribute("projetoForm", ProjetoForm.de(projeto));
        model.addAttribute("acao", "/projetos/" + id);
        model.addAttribute("titulo", "Editar projeto");
        return "projeto-form";
    }

    @PostMapping("/projetos/{id}")
    public String salvar(@PathVariable Long id, @Valid @ModelAttribute ProjetoForm projetoForm,
                         BindingResult erros, Authentication auth, Model model) {
        if (erros.hasErrors()) {
            model.addAttribute("acao", "/projetos/" + id);
            model.addAttribute("titulo", "Editar projeto");
            return "projeto-form";
        }
        service.editar(id, projetoForm, auth.getName());
        return "redirect:/projetos/" + id;
    }
}

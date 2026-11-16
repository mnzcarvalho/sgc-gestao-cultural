package br.edu.aesa.sgc.edital;

import br.edu.aesa.sgc.projeto.RegraDeNegocioException;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class EditalController {

    private final EditalService service;

    public EditalController(EditalService service) {
        this.service = service;
    }

    @GetMapping("/projetos/{projetoId}/editais")
    public String lista(@PathVariable Long projetoId, Authentication auth, Model model) {
        model.addAttribute("lista", service.listar(projetoId, auth.getName()));
        return "editais";
    }

    @GetMapping("/projetos/{projetoId}/editais/novo")
    public String novo(@PathVariable Long projetoId, Authentication auth, Model model) {
        model.addAttribute("projeto", service.projetoParaCadastro(projetoId, auth.getName()));
        model.addAttribute("editalForm", EditalForm.vazio());
        preparar(model, "Novo edital", "/projetos/" + projetoId + "/editais", "/projetos/" + projetoId + "/editais");
        return "edital-form";
    }

    @PostMapping("/projetos/{projetoId}/editais")
    public String criar(@PathVariable Long projetoId, @Valid @ModelAttribute EditalForm editalForm,
                        BindingResult erros, Authentication auth, Model model) {
        if (erros.hasErrors()) {
            model.addAttribute("projeto", service.projetoParaCadastro(projetoId, auth.getName()));
            preparar(model, "Novo edital", "/projetos/" + projetoId + "/editais", "/projetos/" + projetoId + "/editais");
            return "edital-form";
        }
        try {
            Edital edital = service.criar(projetoId, editalForm, auth.getName());
            return "redirect:/editais/" + edital.getId();
        } catch (RegraDeNegocioException e) {
            erros.rejectValue("prazoInscricao", "prazo.passado", e.getMessage());
            model.addAttribute("projeto", service.projetoParaCadastro(projetoId, auth.getName()));
            preparar(model, "Novo edital", "/projetos/" + projetoId + "/editais", "/projetos/" + projetoId + "/editais");
            return "edital-form";
        }
    }

    @GetMapping("/editais/{id}")
    public String detalhe(@PathVariable Long id, Authentication auth, Model model) {
        EditalService.Detalhe detalhe = service.detalhar(id, auth.getName());
        model.addAttribute("detalhe", detalhe);
        model.addAttribute("gestor", detalhe.conferencia() != null);
        return "edital";
    }

    @GetMapping("/editais/{id}/editar")
    public String editar(@PathVariable Long id, Authentication auth, Model model) {
        Edital edital = service.editalParaEdicao(id, auth.getName());
        model.addAttribute("projeto", edital.getProjeto());
        model.addAttribute("editalForm", EditalForm.de(edital));
        preparar(model, "Editar edital", "/editais/" + id, "/editais/" + id);
        return "edital-form";
    }

    @PostMapping("/editais/{id}")
    public String salvar(@PathVariable Long id, @Valid @ModelAttribute EditalForm editalForm,
                         BindingResult erros, Authentication auth, Model model) {
        if (erros.hasErrors()) {
            model.addAttribute("projeto", service.editalParaEdicao(id, auth.getName()).getProjeto());
            preparar(model, "Editar edital", "/editais/" + id, "/editais/" + id);
            return "edital-form";
        }
        try {
            service.editar(id, editalForm, auth.getName());
            return "redirect:/editais/" + id;
        } catch (RegraDeNegocioException e) {
            erros.rejectValue("prazoInscricao", "prazo.passado", e.getMessage());
            model.addAttribute("projeto", service.editalParaEdicao(id, auth.getName()).getProjeto());
            preparar(model, "Editar edital", "/editais/" + id, "/editais/" + id);
            return "edital-form";
        }
    }

    @PostMapping("/editais/{id}/excluir")
    public String excluir(@PathVariable Long id, Authentication auth, RedirectAttributes flash) {
        Long projetoId = service.excluir(id, auth.getName());
        flash.addFlashAttribute("msg", "Edital excluído.");
        return "redirect:/projetos/" + projetoId + "/editais";
    }

    private void preparar(Model model, String titulo, String acao, String voltar) {
        model.addAttribute("titulo", titulo);
        model.addAttribute("acao", acao);
    }
}

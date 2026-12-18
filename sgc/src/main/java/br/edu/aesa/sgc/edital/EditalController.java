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
    private final br.edu.aesa.sgc.editalpe.EditaisPeService editaisPe;
    private final java.time.Clock relogio;

    public EditalController(EditalService service, br.edu.aesa.sgc.editalpe.EditaisPeService editaisPe,
                            java.time.Clock relogio) {
        this.service = service;
        this.editaisPe = editaisPe;
        this.relogio = relogio;
    }

    @GetMapping("/projetos/{projetoId}/editais")
    public String lista(@PathVariable Long projetoId, Authentication auth, Model model) {
        model.addAttribute("lista", service.listar(projetoId, auth.getName()));
        return "editais";
    }

    @GetMapping("/projetos/{projetoId}/editais/novo")
    public String novo(@PathVariable Long projetoId, @RequestParam(required = false) Long origem,
                       Authentication auth, Model model) {
        model.addAttribute("projeto", service.projetoParaCadastro(projetoId, auth.getName()));
        EditalForm form = EditalForm.vazio();
        if (origem != null) {
            var publico = editaisPe.buscarPorId(origem);
            if (publico.isPresent()) {
                form = EditalForm.dePublico(publico.get(), java.time.LocalDate.now(relogio));
                model.addAttribute("origem", publico.get());
            }
        }
        model.addAttribute("editalForm", form);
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
            return "redirect:" + edital.getEndereco();
        } catch (RegraDeNegocioException e) {
            erros.rejectValue("prazoInscricao", "prazo.passado", e.getMessage());
            model.addAttribute("projeto", service.projetoParaCadastro(projetoId, auth.getName()));
            preparar(model, "Novo edital", "/projetos/" + projetoId + "/editais", "/projetos/" + projetoId + "/editais");
            return "edital-form";
        }
    }

    /** Endereço antigo (fora do projeto): leva ao endereço dentro do projeto. */
    @GetMapping("/editais/{id}")
    public String enderecoAntigo(@PathVariable Long id, Authentication auth) {
        return "redirect:" + service.buscar(id, auth.getName()).getEndereco();
    }

    @GetMapping("/editais/{id}/editar")
    public String edicaoNoEnderecoAntigo(@PathVariable Long id, Authentication auth) {
        return "redirect:" + service.buscar(id, auth.getName()).getEndereco() + "/editar";
    }

    @GetMapping("/projetos/{projetoId}/editais/{id}")
    public String detalhe(@PathVariable Long projetoId, @PathVariable Long id, Authentication auth, Model model) {
        EditalService.Detalhe detalhe = service.detalhar(id, auth.getName());
        doProjeto(detalhe.edital(), projetoId);
        model.addAttribute("detalhe", detalhe);
        model.addAttribute("gestor", detalhe.conferencia() != null);          // vê a conferência
        model.addAttribute("podeEditar", service.podeEditar(id, auth.getName()));   // só o criador
        model.addAttribute("situacoes", StatusInscricao.values());
        model.addAttribute("marcos", Edital.MARCOS);
        return "edital";
    }

    @GetMapping("/projetos/{projetoId}/editais/{id}/editar")
    public String editar(@PathVariable Long projetoId, @PathVariable Long id, Authentication auth, Model model) {
        Edital edital = service.editalParaEdicao(id, auth.getName());
        doProjeto(edital, projetoId);
        model.addAttribute("projeto", edital.getProjeto());
        model.addAttribute("editalForm", EditalForm.de(edital));
        preparar(model, "Editar edital", "/projetos/" + projetoIdDe(id, auth) + "/editais/" + id, null);
        return "edital-form";
    }

    @PostMapping({"/editais/{id}", "/projetos/{projetoId}/editais/{id}"})
    public String salvar(@PathVariable Long id, @Valid @ModelAttribute EditalForm editalForm,
                         BindingResult erros, Authentication auth, Model model) {
        if (erros.hasErrors()) {
            model.addAttribute("projeto", service.editalParaEdicao(id, auth.getName()).getProjeto());
            preparar(model, "Editar edital", "/projetos/" + projetoIdDe(id, auth) + "/editais/" + id, null);
            return "edital-form";
        }
        try {
            service.editar(id, editalForm, auth.getName());
            return "redirect:" + service.buscar(id, auth.getName()).getEndereco();
        } catch (RegraDeNegocioException e) {
            erros.rejectValue("prazoInscricao", "prazo.passado", e.getMessage());
            model.addAttribute("projeto", service.editalParaEdicao(id, auth.getName()).getProjeto());
            preparar(model, "Editar edital", "/projetos/" + projetoIdDe(id, auth) + "/editais/" + id, null);
            return "edital-form";
        }
    }

    @PostMapping({"/editais/{id}/acompanhar", "/projetos/{projetoId}/editais/{id}/acompanhar"})
    public String acompanhar(@PathVariable Long id, @RequestParam(required = false) StatusInscricao status,
                             @RequestParam(required = false) String proximaEtapa,
                             @RequestParam(required = false) String proximaEtapaOutra,
                             @RequestParam(required = false)
                             @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE)
                             java.time.LocalDate proximaData,
                             Authentication auth, RedirectAttributes flash) {
        try {
            service.acompanhar(id, status, Edital.marcoEscolhido(proximaEtapa, proximaEtapaOutra), proximaData, auth.getName());
            flash.addFlashAttribute("msg", "Acompanhamento atualizado.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:" + service.buscar(id, auth.getName()).getEndereco();
    }

    @PostMapping({"/editais/{id}/excluir", "/projetos/{projetoId}/editais/{id}/excluir"})
    public String excluir(@PathVariable Long id, Authentication auth, RedirectAttributes flash) {
        Long projetoId = service.excluir(id, auth.getName());
        flash.addFlashAttribute("msg", "Edital excluído.");
        return "redirect:/projetos/" + projetoId + "/editais";
    }

    private void preparar(Model model, String titulo, String acao, String voltar) {
        model.addAttribute("kits", KitsHabilitacao.KITS);
        model.addAttribute("titulo", titulo);
        model.addAttribute("acao", acao);
    }

    /** O edital tem de ser deste projeto: outro número no endereço dá 404. */
    private static void doProjeto(Edital edital, Long projetoId) {
        if (!edital.getProjeto().getId().equals(projetoId)) {
            throw new br.edu.aesa.sgc.projeto.ProjetoNaoEncontradoException();
        }
    }

    private Long projetoIdDe(Long editalId, Authentication auth) {
        return service.buscar(editalId, auth.getName()).getProjeto().getId();
    }
}

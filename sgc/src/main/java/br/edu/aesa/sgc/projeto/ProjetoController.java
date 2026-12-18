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
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class ProjetoController {

    private final ProjetoService service;
    private final EquipeService equipe;
    private final br.edu.aesa.sgc.tarefa.TarefaService tarefas;

    public ProjetoController(ProjetoService service, EquipeService equipe, br.edu.aesa.sgc.tarefa.TarefaService tarefas) {
        this.service = service;
        this.equipe = equipe;
        this.tarefas = tarefas;
    }

    /** Lista só os projetos em que a pessoa logada participa. */
    @GetMapping("/projetos")
    public String lista(Authentication auth, Model model) {
        var lista = service.listarAtivos(auth.getName());
        model.addAttribute("projetos", lista);
        model.addAttribute("arquivados", service.listarArquivados(auth.getName()));
        model.addAttribute("progressos", tarefas.progressos(lista.stream().map(Projeto::getId).toList()));
        model.addAttribute("criei", service.criadosPor(auth.getName()));
        return "projetos";
    }

    @PostMapping("/projetos/{id}/arquivar")
    public String arquivar(@PathVariable Long id, Authentication auth,
                           org.springframework.web.servlet.mvc.support.RedirectAttributes flash) {
        service.arquivar(id, auth.getName());
        flash.addFlashAttribute("msg", "Projeto arquivado só para você: ele saiu da sua lista, da sua Home e dos seus alertas. Para o resto da equipe nada muda.");
        return "redirect:/projetos#arquivados";
    }

    @PostMapping("/projetos/{id}/desarquivar")
    public String desarquivar(@PathVariable Long id, @RequestParam(required = false) String voltar, Authentication auth,
                              org.springframework.web.servlet.mvc.support.RedirectAttributes flash) {
        service.desarquivar(id, auth.getName());
        flash.addFlashAttribute("msg", "Projeto desarquivado. Ele voltou para a lista de projetos.");
        return "lista".equals(voltar) ? "redirect:/projetos" : "redirect:/projetos/" + id;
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
        try {
            Projeto projeto = service.criar(projetoForm, auth.getName());
            return "redirect:/projetos/" + projeto.getId();
        } catch (RegraDeNegocioException e) {
            erros.rejectValue("prazoFinal", "prazo.passado", e.getMessage());
            model.addAttribute("acao", "/projetos");
            model.addAttribute("titulo", "Novo projeto");
            return "projeto-form";
        }
    }

    @GetMapping("/projetos/{id}")
    public String detalhe(@PathVariable Long id, Authentication auth, Model model) {
        EquipeService.Painel painel = equipe.painel(id, auth.getName());
        model.addAttribute("projeto", painel.projeto());
        model.addAttribute("equipe", painel);
        model.addAttribute("podeEditar", painel.podeEditar());
        model.addAttribute("gestor", painel.gestor());
        model.addAttribute("progresso", tarefas.progressos(java.util.List.of(id)).get(id));
        model.addAttribute("arquivadoEm", service.arquivadoPara(id, auth.getName()).orElse(null));
        return "projeto";
    }

    /** Aba Equipe: a tabela com papéis e funções, colocar perfis e convidar. */
    @GetMapping("/projetos/{id}/equipe")
    public String equipe(@PathVariable Long id, Authentication auth, Model model) {
        EquipeService.Painel painel = equipe.painel(id, auth.getName());
        model.addAttribute("projeto", painel.projeto());
        model.addAttribute("equipe", painel);
        model.addAttribute("podeEditar", painel.podeEditar());
        model.addAttribute("gestor", painel.gestor());
        return "equipe";
    }

    /** Ficha técnica para editais: equipe na ordem escolhida, com funções e mini currículo. */
    @GetMapping("/projetos/{id}/ficha-tecnica")
    public String fichaTecnica(@PathVariable Long id, Authentication auth, Model model) {
        EquipeService.Painel painel = equipe.painel(id, auth.getName());
        model.addAttribute("projeto", painel.projeto());
        model.addAttribute("equipe", painel);
        model.addAttribute("eu", auth.getName());
        return "ficha-tecnica";
    }

    @GetMapping("/projetos/{id}/editar")
    public String editar(@PathVariable Long id, Authentication auth, Model model) {
        Projeto projeto = service.buscar(id, auth.getName());
        if (!service.podeEditar(projeto, auth.getName())) {
            throw new SemPermissaoException("Só o proprietário do projeto pode editá-lo.");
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
        try {
            service.editar(id, projetoForm, auth.getName());
            return "redirect:/projetos/" + id;
        } catch (RegraDeNegocioException e) {
            erros.rejectValue("prazoFinal", "prazo.passado", e.getMessage());
            model.addAttribute("acao", "/projetos/" + id);
            model.addAttribute("titulo", "Editar projeto");
            return "projeto-form";
        }
    }
}

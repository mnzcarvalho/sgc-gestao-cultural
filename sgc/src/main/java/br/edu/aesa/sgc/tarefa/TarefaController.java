package br.edu.aesa.sgc.tarefa;

import br.edu.aesa.sgc.projeto.RegraDeNegocioException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

@Controller
public class TarefaController {

    /** Cabeçalho que o script do quadro manda ao arrastar: a resposta vem sem redirecionar a página. */
    static final String CABECALHO_SCRIPT = "X-SGC-Script";

    private final TarefaService service;

    public TarefaController(TarefaService service) {
        this.service = service;
    }

    @GetMapping("/projetos/{id}/tarefas")
    public String quadro(@PathVariable Long id, Authentication auth, Model model) {
        model.addAttribute("quadro", service.quadro(id, auth.getName()));
        model.addAttribute("status", StatusTarefa.values());
        return "tarefas";
    }

    @PostMapping("/projetos/{id}/tarefas")
    public String criar(@PathVariable Long id, @RequestParam(required = false) String titulo,
                        @RequestParam(required = false) String descricao,
                        @RequestParam(required = false) Long responsavelId,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate prazo,
                        @RequestParam(required = false) StatusTarefa status,
                        Authentication auth, RedirectAttributes flash) {
        try {
            service.criar(id, new TarefaService.Form(titulo, descricao, responsavelId, prazo, status), auth.getName());
            flash.addFlashAttribute("msg", "Tarefa criada.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/projetos/" + id + "/tarefas";
    }

    @GetMapping("/tarefas/{id}/editar")
    public String editar(@PathVariable Long id, Authentication auth, Model model) {
        Tarefa tarefa = service.paraEdicao(id, auth.getName());
        model.addAttribute("tarefa", tarefa);
        model.addAttribute("responsaveis", service.responsaveisPossiveis(tarefa.getProjeto().getId(), auth.getName()));
        model.addAttribute("status", StatusTarefa.values());
        return "tarefa-form";
    }

    @PostMapping("/tarefas/{id}")
    public String salvar(@PathVariable Long id, @RequestParam(required = false) String titulo,
                         @RequestParam(required = false) String descricao,
                         @RequestParam(required = false) Long responsavelId,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate prazo,
                         @RequestParam(required = false) StatusTarefa status,
                         Authentication auth, RedirectAttributes flash) {
        try {
            Tarefa t = service.editar(id, new TarefaService.Form(titulo, descricao, responsavelId, prazo, status), auth.getName());
            flash.addFlashAttribute("msg", "Tarefa atualizada.");
            return "redirect:/projetos/" + t.getProjeto().getId() + "/tarefas";
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
            return "redirect:/tarefas/" + id + "/editar";
        }
    }

    /** Move a tarefa. Pelo script (arrastar) responde 204; pelos botões sem script, volta ao quadro. */
    @PostMapping("/tarefas/{id}/mover")
    public String mover(@PathVariable Long id, @RequestParam(required = false) StatusTarefa status,
                        @RequestParam(required = false) Integer posicao,
                        Authentication auth, RedirectAttributes flash) {
        try {
            Tarefa t = service.mover(id, status, posicao, auth.getName());
            return "redirect:/projetos/" + t.getProjeto().getId() + "/tarefas";
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
            return "redirect:/";
        }
    }

    @PostMapping(value = "/tarefas/{id}/mover", headers = CABECALHO_SCRIPT)
    @ResponseBody
    public ResponseEntity<String> moverPeloScript(@PathVariable Long id,
                                                  @RequestParam(required = false) StatusTarefa status,
                                                  @RequestParam(required = false) Integer posicao,
                                                  Authentication auth) {
        try {
            service.mover(id, status, posicao, auth.getName());
            return ResponseEntity.noContent().build();
        } catch (RegraDeNegocioException e) {
            return ResponseEntity.unprocessableEntity().body(e.getMessage());
        }
    }

    @PostMapping("/tarefas/{id}/excluir")
    public String excluir(@PathVariable Long id, Authentication auth, RedirectAttributes flash) {
        Long projetoId = service.excluir(id, auth.getName());
        flash.addFlashAttribute("msg", "Tarefa excluída.");
        return "redirect:/projetos/" + projetoId + "/tarefas";
    }
}

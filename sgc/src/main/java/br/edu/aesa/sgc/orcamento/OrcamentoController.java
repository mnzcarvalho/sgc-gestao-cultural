package br.edu.aesa.sgc.orcamento;

import br.edu.aesa.sgc.projeto.RegraDeNegocioException;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;

@Controller
public class OrcamentoController {

    private final OrcamentoService service;

    public OrcamentoController(OrcamentoService service) {
        this.service = service;
    }

    @GetMapping("/projetos/{id}/orcamento")
    public String painel(@PathVariable Long id, Authentication auth, Model model) {
        model.addAttribute("p", service.painel(id, auth.getName()));
        model.addAttribute("etapas", EtapaOrcamento.values());
        return "orcamento";
    }

    @PostMapping("/projetos/{id}/orcamento")
    public String adicionar(@PathVariable Long id, @RequestParam(required = false) EtapaOrcamento etapa,
                            @RequestParam(required = false) String descricao,
                            @RequestParam(required = false) String justificativa,
                            @RequestParam(required = false) String unidade,
                            @RequestParam(required = false) String quantidade,
                            @RequestParam(required = false) String valorUnitario,
                            @RequestParam(required = false) String referenciaPreco,
                            Authentication auth, RedirectAttributes flash) {
        try {
            service.adicionar(id, new OrcamentoService.Form(etapa, descricao, justificativa, unidade, quantidade,
                    valorUnitario, referenciaPreco), auth.getName());
            flash.addFlashAttribute("msg", "Item incluído no orçamento.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/projetos/" + id + "/orcamento" + (etapa == null ? "" : "#etapa-" + etapa);
    }

    @PostMapping("/projetos/{id}/orcamento/limite")
    public String limite(@PathVariable Long id, @RequestParam(required = false) String limite,
                         Authentication auth, RedirectAttributes flash) {
        try {
            service.definirLimite(id, limite, auth.getName());
            flash.addFlashAttribute("msg", limite == null || limite.isBlank() ? "Teto removido." : "Teto do orçamento salvo.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/projetos/" + id + "/orcamento";
    }

    @GetMapping("/orcamento/itens/{id}/editar")
    public String editar(@PathVariable Long id, Authentication auth, Model model) {
        model.addAttribute("item", service.paraEdicao(id, auth.getName()));
        model.addAttribute("etapas", EtapaOrcamento.values());
        return "orcamento-item";
    }

    @PostMapping("/orcamento/itens/{id}")
    public String salvar(@PathVariable Long id, @RequestParam(required = false) EtapaOrcamento etapa,
                         @RequestParam(required = false) String descricao,
                         @RequestParam(required = false) String justificativa,
                         @RequestParam(required = false) String unidade,
                         @RequestParam(required = false) String quantidade,
                         @RequestParam(required = false) String valorUnitario,
                         @RequestParam(required = false) String referenciaPreco,
                         Authentication auth, RedirectAttributes flash) {
        try {
            ItemOrcamento item = service.editar(id, new OrcamentoService.Form(etapa, descricao, justificativa, unidade,
                    quantidade, valorUnitario, referenciaPreco), auth.getName());
            flash.addFlashAttribute("msg", "Item atualizado.");
            return "redirect:/projetos/" + item.getProjeto().getId() + "/orcamento";
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
            return "redirect:/orcamento/itens/" + id + "/editar";
        }
    }

    @PostMapping("/orcamento/itens/{id}/excluir")
    public String excluir(@PathVariable Long id, Authentication auth, RedirectAttributes flash) {
        Long projetoId = service.excluir(id, auth.getName());
        flash.addFlashAttribute("msg", "Item tirado do orçamento.");
        return "redirect:/projetos/" + projetoId + "/orcamento";
    }

    @GetMapping("/projetos/{id}/orcamento.csv")
    public ResponseEntity<byte[]> csv(@PathVariable Long id, Authentication auth) {
        byte[] corpo = service.csv(id, auth.getName()).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("orcamento-projeto-" + id + ".csv").build().toString())
                .body(corpo);
    }
}

package br.edu.aesa.sgc.editalpe;

import br.edu.aesa.sgc.projeto.RegraDeNegocioException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class EditaisPeController {

    private final EditaisPeService service;

    public EditaisPeController(EditaisPeService service) {
        this.service = service;
    }

    @GetMapping("/editais-pe")
    public String lista(@RequestParam(required = false) String q,
                        @RequestParam(required = false) EditaisPeService.FiltroSituacao situacao,
                        @RequestParam(required = false) String area,
                        @RequestParam(required = false) String mecanismo,
                        @RequestParam(required = false) String abrangencia,
                        @RequestParam(required = false) String municipio,
                        @RequestParam(required = false) String proponente,
                        @RequestParam(required = false) EditaisPeService.Faixa valor,
                        @RequestParam(required = false) EditaisPeService.Ordem ordem,
                        @RequestParam(defaultValue = "false") boolean salvos,
                        @RequestParam(defaultValue = "1") int pagina,
                        jakarta.servlet.http.HttpServletRequest pedido,
                        Authentication auth, Model model) {
        model.addAttribute("voltar", "/editais-pe" + (pedido.getQueryString() == null ? "" : "?" + pedido.getQueryString()));
        EditaisPeService.Filtro filtro = new EditaisPeService.Filtro(q, situacao, area, mecanismo, abrangencia,
                municipio, proponente, valor, ordem, salvos, pagina);
        model.addAttribute("r", service.buscar(filtro, auth.getName()));
        model.addAttribute("situacoes", EditaisPeService.FiltroSituacao.values());
        model.addAttribute("faixas", EditaisPeService.Faixa.values());
        model.addAttribute("ordens", EditaisPeService.Ordem.values());
        return "editais-pe";
    }

    @GetMapping("/editais-pe/{id}")
    public String detalhe(@PathVariable Long id, Authentication auth, Model model) {
        model.addAttribute("d", service.detalhe(id, auth.getName()));
        return "edital-pe";
    }

    @PostMapping("/editais-pe/{id}/salvar")
    public String salvar(@PathVariable Long id, @RequestParam(required = false) String voltar,
                         Authentication auth, RedirectAttributes flash) {
        boolean salvo = service.alternarSalvo(id, auth.getName());
        flash.addFlashAttribute("msg", salvo ? "Edital salvo. Você recebe um alerta quando o prazo estiver perto."
                : "Edital removido dos salvos.");
        return "redirect:" + voltarSeguro(voltar, "/editais-pe/" + id);
    }

    /** Pelo script (estrela da lista): responde "salvo" ou "removido" sem recarregar. */
    @PostMapping(value = "/editais-pe/{id}/salvar", headers = "X-SGC-Script")
    @ResponseBody
    public ResponseEntity<String> salvarPeloScript(@PathVariable Long id, Authentication auth) {
        return ResponseEntity.ok(service.alternarSalvo(id, auth.getName()) ? "salvo" : "removido");
    }

    @PostMapping("/editais-pe/{id}/projeto")
    public String levarParaProjeto(@PathVariable Long id, @RequestParam(required = false) Long projetoId,
                                   Authentication auth, RedirectAttributes flash) {
        try {
            return "redirect:" + service.enderecoParaProjeto(id, projetoId, auth.getName());
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
            return "redirect:/editais-pe/" + id;
        }
    }

    @PostMapping("/editais-pe/atualizar")
    public String atualizar(RedirectAttributes flash) {
        if (service.atualizarAgora()) {
            flash.addFlashAttribute("msg", "Editais atualizados agora.");
        } else {
            flash.addFlashAttribute("erro", "A lista foi atualizada há pouco. Tente de novo em alguns minutos.");
        }
        return "redirect:/editais-pe";
    }

    /** Só volta para páginas do próprio catálogo (evita redirecionar para fora do sistema). */
    static String voltarSeguro(String voltar, String padrao) {
        if (voltar != null && voltar.startsWith("/editais-pe") && !voltar.contains("//") && !voltar.contains("\\")) {
            return voltar;
        }
        return padrao;
    }
}

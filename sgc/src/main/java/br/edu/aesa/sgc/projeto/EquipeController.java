package br.edu.aesa.sgc.projeto;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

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
        return "redirect:/projetos/" + id + "/equipe";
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
        return "redirect:/projetos/" + id + "/equipe";
    }

    /** Coloca na equipe uma pessoa da agenda particular (sem acesso ao sistema). */
    @PostMapping("/projetos/{id}/equipe/agenda")
    public String adicionarDaAgenda(@PathVariable Long id, @RequestParam(required = false) Long contatoId,
                                    @RequestParam(required = false) List<Long> funcoes,
                                    Authentication auth, RedirectAttributes flash) {
        try {
            equipe.adicionarContato(id, contatoId, funcoes, auth.getName());
            flash.addFlashAttribute("msg", "Pessoa colocada na equipe.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/projetos/" + id + "/equipe";
    }

    @PostMapping("/projetos/{id}/integrantes/{integranteId}/remover")
    public String removerDaAgenda(@PathVariable Long id, @PathVariable Long integranteId,
                                  Authentication auth, RedirectAttributes flash) {
        try {
            equipe.removerContato(id, integranteId, auth.getName());
            flash.addFlashAttribute("msg", "Pessoa tirada da equipe.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/projetos/" + id + "/equipe";
    }

    /** Ordem nova da equipe, mandada pelo script ao arrastar uma linha. */
    @PostMapping(value = "/projetos/{id}/equipe/ordem", headers = "X-SGC-Script")
    @org.springframework.web.bind.annotation.ResponseBody
    public org.springframework.http.ResponseEntity<String> reordenar(@PathVariable Long id,
                                                                     @RequestParam(required = false) List<Long> ids,
                                                                     Authentication auth) {
        try {
            equipe.reordenar(id, ids, auth.getName());
            return org.springframework.http.ResponseEntity.noContent().build();
        } catch (RegraDeNegocioException e) {
            return org.springframework.http.ResponseEntity.unprocessableEntity().body(e.getMessage());
        }
    }

    @PostMapping("/projetos/{id}/integrantes/{integranteId}/ficha")
    public String salvarFicha(@PathVariable Long id, @PathVariable Long integranteId,
                              @RequestParam(required = false) String miniCurriculo,
                              @RequestParam(required = false) String linkPortfolio,
                              @RequestParam(required = false) String voltar,
                              Authentication auth, RedirectAttributes flash) {
        try {
            equipe.definirFicha(id, integranteId, miniCurriculo, linkPortfolio, voltar != null, auth.getName());
            flash.addFlashAttribute("msg", voltar != null ? "A ficha voltou ao texto da própria pessoa."
                    : "Ficha técnica salva só neste projeto.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/projetos/" + id + "/ficha-tecnica#pessoa-" + integranteId;
    }

    /** Cria uma função nova no catálogo e já a dá à pessoa (o "+ Criar" da busca de funções da equipe). */
    @PostMapping("/projetos/{id}/integrantes/{integranteId}/funcoes/nova")
    public String criarFuncao(@PathVariable Long id, @PathVariable Long integranteId,
                              @RequestParam(required = false) String novaFuncao,
                              @RequestParam(required = false) List<Long> funcoes,
                              Authentication auth, RedirectAttributes flash) {
        try {
            equipe.criarFuncao(id, integranteId, novaFuncao, funcoes, auth.getName());
            flash.addFlashAttribute("msg", "Função criada e escolhida.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/projetos/" + id + "/equipe";
    }

    @GetMapping("/projetos/{id}/integrantes/{integranteId}/funcoes")
    public String funcoes(@PathVariable Long id, @PathVariable Long integranteId, Authentication auth, Model model,
                          RedirectAttributes flash) {
        try {
            model.addAttribute("painel", equipe.painelFuncoes(id, integranteId, auth.getName()));
            return "integrante-funcoes";
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
            return "redirect:/projetos/" + id + "/equipe";
        }
    }

    @PostMapping("/projetos/{id}/integrantes/{integranteId}/funcoes")
    public String salvarFuncoes(@PathVariable Long id, @PathVariable Long integranteId,
                                @RequestParam(required = false) List<Long> funcoes,
                                Authentication auth, RedirectAttributes flash) {
        try {
            equipe.definirFuncoes(id, integranteId, funcoes, auth.getName());
            flash.addFlashAttribute("msg", "Funções atualizadas.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/projetos/" + id + "/equipe";
    }
}

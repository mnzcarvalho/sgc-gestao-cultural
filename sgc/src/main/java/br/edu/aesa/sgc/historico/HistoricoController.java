package br.edu.aesa.sgc.historico;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class HistoricoController {

    private final HistoricoService service;
    private final HistoricoPessoasService pessoas;

    public HistoricoController(HistoricoService service, HistoricoPessoasService pessoas) {
        this.service = service;
        this.pessoas = pessoas;
    }

    /** Abas: "Projetos" (escolha do projeto) e "Pessoas" (perfis e seus documentos). */
    @GetMapping("/historico")
    public String historico(@RequestParam(required = false) String aba, @RequestParam(required = false) Long pessoa,
                            @RequestParam(defaultValue = "0") int quantos, Authentication auth, Model model) {
        boolean dePessoas = "pessoas".equals(aba);
        model.addAttribute("aba", dePessoas ? "pessoas" : "projetos");
        model.addAttribute("porPagina", HistoricoService.POR_PAGINA);
        if (dePessoas) {
            model.addAttribute("hp", pessoas.listar(auth.getName(), pessoa, quantos));
            return "historico";
        }
        var resumo = service.resumoPorProjeto(auth.getName());
        model.addAttribute("ativos", resumo.stream().filter(r -> !r.arquivado()).toList());
        model.addAttribute("arquivados", resumo.stream().filter(HistoricoService.ResumoProjeto::arquivado).toList());
        return "historico";
    }

    @GetMapping("/projetos/{id}/historico")
    public String doProjeto(@PathVariable Long id, @RequestParam(required = false) String assunto,
                            @RequestParam(defaultValue = "0") int quantos, Authentication auth, Model model) {
        Assunto filtro = null;
        if (assunto != null && !assunto.isBlank()) {
            try {
                filtro = Assunto.valueOf(assunto);
            } catch (IllegalArgumentException e) {
                filtro = null;   // filtro desconhecido: mostra tudo
            }
        }
        model.addAttribute("h", service.doProjeto(id, auth.getName(), filtro, quantos));
        model.addAttribute("assuntos", Assunto.values());
        model.addAttribute("porPagina", HistoricoService.POR_PAGINA);
        return "historico-projeto";
    }
}

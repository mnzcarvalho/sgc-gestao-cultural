package br.edu.aesa.sgc.projeto;

import br.edu.aesa.sgc.alerta.AlertaService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    private final ProjetoService projetos;
    private final AlertaService alertas;
    private final br.edu.aesa.sgc.tarefa.TarefaService tarefas;
    private final br.edu.aesa.sgc.editalpe.EditaisPeService editaisPe;

    public HomeController(ProjetoService projetos, AlertaService alertas, br.edu.aesa.sgc.tarefa.TarefaService tarefas,
                          br.edu.aesa.sgc.editalpe.EditaisPeService editaisPe) {
        this.projetos = projetos;
        this.alertas = alertas;
        this.tarefas = tarefas;
        this.editaisPe = editaisPe;
    }

    @GetMapping("/")
    public String home(Authentication auth, Model model) {
        var lista = projetos.listarDoUsuario(auth.getName());
        model.addAttribute("projetos", lista);
        model.addAttribute("progressos", tarefas.progressos(lista.stream().map(Projeto::getId).toList()));
        model.addAttribute("alertas", alertas.alertasDe(auth.getName()));
        model.addAttribute("editaisPe", editaisPe.resumoHome(auth.getName()));
        return "home";
    }
}

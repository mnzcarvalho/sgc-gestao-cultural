package br.edu.aesa.sgc.documento;

import br.edu.aesa.sgc.projeto.RegraDeNegocioException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Lixeira (menu lateral): documentos de perfis excluídos nos últimos 10 dias, para restaurar ou apagar de vez. */
@Controller
public class LixeiraController {

    private final PerfilDocumentoService documentos;

    public LixeiraController(PerfilDocumentoService documentos) {
        this.documentos = documentos;
    }

    @GetMapping({"/lixeira", "/Lixeira"})
    public String lixeira(Authentication auth, Model model) {
        model.addAttribute("itens", documentos.lixeiraDoUsuario(auth.getName()));
        model.addAttribute("dias", DocumentoPessoal.DIAS_NA_LIXEIRA);
        return "lixeira";
    }

    @PostMapping("/lixeira/{docId}/restaurar")
    public String restaurar(@PathVariable Long docId, Authentication auth, RedirectAttributes flash) {
        int projetos = documentos.restaurar(docId, auth.getName());
        flash.addFlashAttribute("msg", projetos == 0 ? "Documento restaurado."
                : "Documento restaurado e incluído de novo em " + (projetos == 1 ? "1 projeto." : projetos + " projetos."));
        return "redirect:/lixeira";
    }

    @PostMapping("/lixeira/{docId}/apagar-de-vez")
    public String apagarDeVez(@PathVariable Long docId, Authentication auth, RedirectAttributes flash) {
        try {
            documentos.excluirDeVez(docId, auth.getName());
            flash.addFlashAttribute("msg", "Documento apagado de vez.");
        } catch (RegraDeNegocioException e) {
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/lixeira";
    }
}

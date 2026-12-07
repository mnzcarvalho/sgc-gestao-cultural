package br.edu.aesa.sgc.chat;

import br.edu.aesa.sgc.projeto.RegraDeNegocioException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * Telas do chat. Sem JavaScript tudo funciona com formulário comum e recarregando a página;
 * com o script, o envio não recarrega e as mensagens novas aparecem sozinhas.
 */
@Controller
public class ChatController {

    static final String CABECALHO_SCRIPT = "X-SGC-Script";

    private final ChatService service;

    public ChatController(ChatService service) {
        this.service = service;
    }

    @GetMapping("/chat")
    public String inicio(Authentication auth, Model model) {
        model.addAttribute("painel", service.painel(auth.getName()));
        return "chat";
    }

    @GetMapping("/chat/projetos/{id}")
    public String projeto(@PathVariable Long id, Authentication auth, Model model) {
        model.addAttribute("tela", service.abrirProjeto(id, auth.getName()));
        model.addAttribute("painel", service.painel(auth.getName()));
        return "chat";
    }

    @GetMapping("/chat/pessoas/{id}")
    public String pessoa(@PathVariable Long id, Authentication auth, Model model) {
        model.addAttribute("tela", service.abrirPessoa(id, auth.getName()));
        model.addAttribute("painel", service.painel(auth.getName()));
        return "chat";
    }

    @PostMapping("/chat/projetos/{id}")
    public Object enviarNoProjeto(@PathVariable Long id, @RequestParam(required = false) String texto,
                                  @RequestHeader(value = CABECALHO_SCRIPT, required = false) String script,
                                  Authentication auth, RedirectAttributes flash) {
        return enviar(() -> service.enviarProjeto(id, texto, auth.getName()), "/chat/projetos/" + id, script, flash);
    }

    @PostMapping("/chat/pessoas/{id}")
    public Object enviarParaPessoa(@PathVariable Long id, @RequestParam(required = false) String texto,
                                   @RequestHeader(value = CABECALHO_SCRIPT, required = false) String script,
                                   Authentication auth, RedirectAttributes flash) {
        return enviar(() -> service.enviarPessoa(id, texto, auth.getName()), "/chat/pessoas/" + id, script, flash);
    }

    /** Pedaço de HTML com as mensagens depois de um id (o script chama a cada poucos segundos). */
    @GetMapping("/chat/projetos/{id}/novas")
    public String novasDoProjeto(@PathVariable Long id, @RequestParam(required = false) Long depois,
                                 Authentication auth, Model model) {
        return pedaco(service.novasDoProjeto(id, depois, auth.getName()), auth, model);
    }

    @GetMapping("/chat/pessoas/{id}/novas")
    public String novasComPessoa(@PathVariable Long id, @RequestParam(required = false) Long depois,
                                 Authentication auth, Model model) {
        return pedaco(service.novasComPessoa(id, depois, auth.getName()), auth, model);
    }

    /** Quem está logado, para a página saber quais mensagens são "minhas". */
    @ModelAttribute("meuEmail")
    public String meuEmail(Authentication auth) {
        return auth == null ? null : auth.getName();
    }

    private String pedaco(List<Mensagem> novas, Authentication auth, Model model) {
        model.addAttribute("mensagens", novas);
        return "chat :: mensagens";
    }

    private Object enviar(Runnable acao, String volta, String script, RedirectAttributes flash) {
        try {
            acao.run();
            if (script != null) {
                return ResponseEntity.noContent().build();
            }
        } catch (RegraDeNegocioException e) {
            if (script != null) {
                return ResponseEntity.unprocessableEntity().body(e.getMessage());
            }
            flash.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:" + volta + "#fim";
    }
}

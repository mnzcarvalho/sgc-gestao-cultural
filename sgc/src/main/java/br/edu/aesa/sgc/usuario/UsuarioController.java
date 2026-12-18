package br.edu.aesa.sgc.usuario;

import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@Controller
public class UsuarioController {

    private final UsuarioService service;
    private final ConfirmacaoEmailService confirmacao;
    /** Endereço fixo do site para os links do e-mail (SGC_ENDERECO_SITE). Vazio = usa o endereço do pedido. */
    private final String enderecoFixo;

    public UsuarioController(UsuarioService service, ConfirmacaoEmailService confirmacao,
                             @Value("${SGC_ENDERECO_SITE:}") String enderecoFixo) {
        this.service = service;
        this.confirmacao = confirmacao;
        this.enderecoFixo = enderecoFixo.strip().replaceAll("/+$", "");
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/cadastro")
    public String formulario(Model model) {
        model.addAttribute("cadastroForm", new CadastroForm("", "", ""));
        return "cadastro";
    }

    @PostMapping("/cadastro")
    public String cadastrar(@Valid @ModelAttribute CadastroForm cadastroForm, BindingResult erros,
                            Model model, RedirectAttributes redirecionar) {
        if (erros.hasErrors()) {
            return "cadastro";
        }
        Usuario novo;
        try {
            novo = service.cadastrar(cadastroForm);
        } catch (EmailJaCadastradoException e) {
            erros.rejectValue("email", "duplicado", e.getMessage());
            // conta parada esperando o link: a tela mostra "Reenviar link" com esse e-mail
            model.addAttribute("reenviarPara", e.isAguardandoConfirmacao()
                    ? cadastroForm.email().trim().toLowerCase() : null);
            return "cadastro";
        }
        confirmacao.enviarLink(novo, enderecoDoSite());
        // o e-mail vai na sessão (flash), não no endereço da página
        redirecionar.addFlashAttribute("emailEnviado", novo.getEmail());
        return "redirect:/cadastro/confirme";
    }

    /** "Enviamos um link para o seu e-mail", com a opção de pedir outro. */
    @GetMapping("/cadastro/confirme")
    public String aguardandoConfirmacao(Model model) {
        model.addAttribute("estado", "enviado");
        return "confirmacao";
    }

    /** O link do e-mail aponta para cá. */
    @GetMapping("/cadastro/confirmar")
    public String confirmar(@RequestParam(required = false) String token, Model model) {
        ConfirmacaoEmailService.Resultado resultado = confirmacao.confirmar(token);
        if (resultado == ConfirmacaoEmailService.Resultado.CONFIRMADO) {
            return "redirect:/login?confirmado";
        }
        model.addAttribute("estado", resultado == ConfirmacaoEmailService.Resultado.EXPIRADO ? "expirado" : "invalido");
        return "confirmacao";
    }

    @PostMapping("/cadastro/reenviar")
    public String reenviar(@RequestParam(required = false) String email, RedirectAttributes redirecionar) {
        confirmacao.reenviar(email, enderecoDoSite());
        redirecionar.addFlashAttribute("emailEnviado", email == null ? "" : email.trim().toLowerCase());
        redirecionar.addFlashAttribute("reenviado", true);
        return "redirect:/cadastro/confirme";
    }

    /**
     * Início do link mandado por e-mail. Com SGC_ENDERECO_SITE definido, usa sempre ele (mais seguro:
     * ninguém consegue trocar o domínio do link mexendo no cabeçalho Host). Sem ele, usa o endereço
     * por onde o pedido chegou; no túnel vem https://... pelos cabeçalhos do proxy.
     */
    private String enderecoDoSite() {
        return enderecoFixo.isEmpty()
                ? ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString()
                : enderecoFixo;
    }
}

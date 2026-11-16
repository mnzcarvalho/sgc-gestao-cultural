package br.edu.aesa.sgc.projeto;

import br.edu.aesa.sgc.catalogo.CatalogoService;
import br.edu.aesa.sgc.catalogo.TipoOpcao;
import br.edu.aesa.sgc.contato.ContatoService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Página Pessoas: a agenda particular, quem colabora com você e o catálogo de funções e categorias. */
@Controller
public class PessoaController {

    private final PessoaService service;
    private final ContatoService contatos;
    private final CatalogoService catalogo;

    public PessoaController(PessoaService service, ContatoService contatos, CatalogoService catalogo) {
        this.service = service;
        this.contatos = contatos;
        this.catalogo = catalogo;
    }

    @GetMapping("/pessoas")
    public String lista(Authentication auth, Model model) {
        model.addAttribute("colegas", service.listarColegas(auth.getName()));
        model.addAttribute("agenda", contatos.listar(auth.getName()));
        model.addAttribute("funcoes", catalogo.minhas(TipoOpcao.FUNCAO, auth.getName()));
        model.addAttribute("categorias", catalogo.minhas(TipoOpcao.CATEGORIA_DOC, auth.getName()));
        return "pessoas";
    }
}

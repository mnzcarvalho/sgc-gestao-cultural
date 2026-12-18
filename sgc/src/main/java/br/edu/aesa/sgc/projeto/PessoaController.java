package br.edu.aesa.sgc.projeto;

import br.edu.aesa.sgc.catalogo.CatalogoService;
import br.edu.aesa.sgc.catalogo.TipoOpcao;
import br.edu.aesa.sgc.contato.ContatoService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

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
        model.addAttribute("resumo", service.resumoDaAgenda(auth.getName()));
        model.addAttribute("funcoes", catalogo.minhas(TipoOpcao.FUNCAO, auth.getName()));
        model.addAttribute("categorias", catalogo.minhas(TipoOpcao.CATEGORIA_DOC, auth.getName()));
        return "pessoas";
    }

    /** Endereço antigo da página da pessoa da agenda: agora é o perfil. */
    @GetMapping("/pessoas/agenda/{id}")
    public String daAgenda(@PathVariable Long id) {
        return "redirect:/pessoas/perfil/" + id;
    }

    /** Um perfil da agenda dentro do projeto (só para o criador e os gerentes). */
    @GetMapping("/projetos/{projetoId}/perfis/{contatoId}")
    public String perfilNoProjeto(@PathVariable Long projetoId, @PathVariable Long contatoId, Authentication auth, Model model) {
        model.addAttribute("p", service.perfilNoProjeto(projetoId, contatoId, auth.getName()));
        return "pessoa-projeto";
    }

    /** Uma pessoa com login dentro do projeto (só para o criador e os gerentes). */
    @GetMapping("/projetos/{projetoId}/pessoas/{usuarioId}")
    public String noProjeto(@PathVariable Long projetoId, @PathVariable Long usuarioId, Authentication auth, Model model) {
        model.addAttribute("p", service.pessoaNoProjeto(projetoId, usuarioId, auth.getName()));
        return "pessoa-projeto";
    }
}

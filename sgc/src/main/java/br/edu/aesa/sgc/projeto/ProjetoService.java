package br.edu.aesa.sgc.projeto;

import br.edu.aesa.sgc.historico.HistoricoService;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Regras dos projetos. Toda consulta é feita em nome de uma pessoa (o e-mail de quem está logado). */
@Service
@Transactional
public class ProjetoService {

    private final ProjetoRepository projetos;
    private final UsuarioRepository usuarios;
    private final HistoricoService historico;

    public ProjetoService(ProjetoRepository projetos, UsuarioRepository usuarios, HistoricoService historico) {
        this.projetos = projetos;
        this.usuarios = usuarios;
        this.historico = historico;
    }

    /** Quem cria o projeto vira o CRIADOR dele. */
    public Projeto criar(ProjetoForm form, String emailLogado) {
        Usuario usuario = usuario(emailLogado);
        Projeto projeto = new Projeto(form.nome().trim(), textoOuNulo(form.descricao()), form.prazoFinal());
        projeto.adicionarPessoa(usuario, Papel.CRIADOR);
        Projeto salvo = projetos.save(projeto);
        historico.registrar(salvo, emailLogado, "criou o projeto", false);
        return salvo;
    }

    @Transactional(readOnly = true)
    public List<Projeto> listarDoUsuario(String emailLogado) {
        return projetos.findDoUsuario(usuario(emailLogado).getId());
    }

    /** Devolve o projeto com a equipe, ou erro 404 se a pessoa não participa dele. */
    @Transactional(readOnly = true)
    public Projeto buscar(Long projetoId, String emailLogado) {
        return projetos.findVisivel(projetoId, usuario(emailLogado).getId())
                .orElseThrow(ProjetoNaoEncontradoException::new);
    }

    @Transactional(readOnly = true)
    public boolean podeEditar(Projeto projeto, String emailLogado) {
        return projeto.temPapel(usuario(emailLogado).getId(), Papel.CRIADOR);
    }

    @Transactional(readOnly = true)
    public boolean ehGestor(Projeto projeto, String emailLogado) {
        return projeto.ehGestor(usuario(emailLogado).getId());
    }

    /** Só o CRIADOR edita as informações do projeto. */
    public Projeto editar(Long projetoId, ProjetoForm form, String emailLogado) {
        Projeto projeto = buscar(projetoId, emailLogado);
        if (!podeEditar(projeto, emailLogado)) {
            throw new SemPermissaoException("Só o criador do projeto pode editá-lo.");
        }
        projeto.editar(form.nome().trim(), textoOuNulo(form.descricao()), form.prazoFinal());
        historico.registrar(projeto, emailLogado, "editou as informações do projeto", false);
        return projeto;
    }

    private Usuario usuario(String email) {
        return usuarios.findByEmail(email).orElseThrow();
    }

    private String textoOuNulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}

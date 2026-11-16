package br.edu.aesa.sgc.projeto;

import br.edu.aesa.sgc.historico.HistoricoService;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Gerencia quem participa do projeto e com qual papel. Só o CRIADOR mexe na equipe. */
@Service
@Transactional
public class EquipeService {

    private final ProjetoService projetos;
    private final UsuarioRepository usuarios;
    private final HistoricoService historico;

    public EquipeService(ProjetoService projetos, UsuarioRepository usuarios, HistoricoService historico) {
        this.projetos = projetos;
        this.usuarios = usuarios;
        this.historico = historico;
    }

    /** Adiciona uma pessoa JÁ cadastrada (pelo e-mail) ao projeto. */
    public void adicionar(Long projetoId, String emailPessoa, Papel papel, String emailLogado) {
        Projeto projeto = projetoEditavel(projetoId, emailLogado);
        if (papel == null || papel == Papel.CRIADOR) {
            throw new RegraDeNegocioException("Escolha o papel Gerente ou Colaborador.");
        }
        String email = emailPessoa == null ? "" : emailPessoa.trim().toLowerCase();
        Usuario pessoa = usuarios.findByEmail(email)
                .orElseThrow(() -> new RegraDeNegocioException("Não existe pessoa cadastrada com este e-mail."));
        projeto.adicionarPessoa(pessoa, papel);
        historico.registrar(projeto, emailLogado, "adicionou " + pessoa.getNome() + " como " + papel, false);
    }

    public void removerPapel(Long projetoId, Long participacaoId, String emailLogado) {
        Projeto projeto = projetoEditavel(projetoId, emailLogado);
        Participacao alvo = projeto.getParticipacoes().stream()
                .filter(p -> participacaoId.equals(p.getId())).findFirst().orElse(null);
        projeto.removerParticipacao(participacaoId);
        historico.registrar(projeto, emailLogado, "removeu o papel " + alvo.getPapel() + " de " + alvo.getUsuario().getNome(), false);
    }

    private Projeto projetoEditavel(Long projetoId, String emailLogado) {
        Projeto projeto = projetos.buscar(projetoId, emailLogado);
        if (!projetos.podeEditar(projeto, emailLogado)) {
            throw new SemPermissaoException("Só o criador do projeto pode mexer na equipe.");
        }
        return projeto;
    }
}

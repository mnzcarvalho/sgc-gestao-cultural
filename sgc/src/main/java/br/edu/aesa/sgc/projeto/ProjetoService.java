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
    private final ArquivamentoRepository arquivamentos;
    private final java.time.Clock relogio;

    public ProjetoService(ProjetoRepository projetos, UsuarioRepository usuarios, HistoricoService historico,
                          ArquivamentoRepository arquivamentos, java.time.Clock relogio) {
        this.projetos = projetos;
        this.arquivamentos = arquivamentos;
        this.usuarios = usuarios;
        this.historico = historico;
        this.relogio = relogio;
    }

    /** Quem cria o projeto vira o CRIADOR dele. */
    public Projeto criar(ProjetoForm form, String emailLogado) {
        prazoNaoPassado(form.prazoFinal(), null);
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

    /** Um projeto que a pessoa arquivou para si, com a data. */
    public record Arquivado(Projeto projeto, java.time.LocalDateTime arquivadoEm) { }

    /** Os projetos que a pessoa não arquivou: é o que aparece na Home e na lista de projetos dela. */
    @Transactional(readOnly = true)
    public List<Projeto> listarAtivos(String emailLogado) {
        Usuario eu = usuario(emailLogado);
        var arquivados = arquivamentos.mapaDoUsuario(eu.getId());
        return projetos.findDoUsuario(eu.getId()).stream().filter(p -> !arquivados.containsKey(p.getId())).toList();
    }

    /** Ids dos projetos que a pessoa criou (para marcar "Criador" na lista). */
    @Transactional(readOnly = true)
    public java.util.Set<Long> criadosPor(String emailLogado) {
        Long eu = usuario(emailLogado).getId();
        return projetos.findDoUsuario(eu).stream().filter(p -> p.ehCriador(eu)).map(Projeto::getId)
                .collect(java.util.stream.Collectors.toSet());
    }

    /** Os projetos que a pessoa arquivou, do mais recente para o mais antigo. */
    @Transactional(readOnly = true)
    public List<Arquivado> listarArquivados(String emailLogado) {
        Usuario eu = usuario(emailLogado);
        var arquivados = arquivamentos.mapaDoUsuario(eu.getId());
        return projetos.findDoUsuario(eu.getId()).stream()
                .filter(p -> arquivados.containsKey(p.getId()))
                .map(p -> new Arquivado(p, arquivados.get(p.getId())))
                .sorted(java.util.Comparator.comparing(Arquivado::arquivadoEm).reversed())
                .toList();
    }

    /** Quando a pessoa arquivou este projeto (vazio se não arquivou). */
    @Transactional(readOnly = true)
    public java.util.Optional<java.time.LocalDateTime> arquivadoPara(Long projetoId, String emailLogado) {
        return arquivamentos.findByProjetoIdAndUsuarioId(projetoId, usuario(emailLogado).getId())
                .map(Arquivamento::getArquivadoEm);
    }

    /** Qualquer participante arquiva o projeto só para si; os outros continuam vendo normalmente. */
    public void arquivar(Long projetoId, String emailLogado) {
        Projeto projeto = buscar(projetoId, emailLogado);
        Usuario eu = usuario(emailLogado);
        if (arquivamentos.findByProjetoIdAndUsuarioId(projetoId, eu.getId()).isEmpty()) {
            arquivamentos.save(new Arquivamento(projeto, eu, java.time.LocalDateTime.now(relogio)));
            historico.registrar(projeto, emailLogado, "arquivou o projeto (só para si)",
                    br.edu.aesa.sgc.historico.Visibilidade.AUTOR);
        }
    }

    public void desarquivar(Long projetoId, String emailLogado) {
        Projeto projeto = buscar(projetoId, emailLogado);
        arquivamentos.findByProjetoIdAndUsuarioId(projetoId, usuario(emailLogado).getId()).ifPresent(a -> {
            arquivamentos.delete(a);
            historico.registrar(projeto, emailLogado, "desarquivou o projeto (só para si)",
                    br.edu.aesa.sgc.historico.Visibilidade.AUTOR);
        });
    }

    /** O que a moldura das páginas precisa saber do projeto aberto: nome (para o caminho no topo) e se sou o criador. */
    public record NaTela(Long id, String nome, boolean criador) { }

    @Transactional(readOnly = true)
    public java.util.Optional<NaTela> naTela(Long projetoId, String emailLogado) {
        Long eu = usuario(emailLogado).getId();
        return projetos.findVisivel(projetoId, eu).map(p -> new NaTela(p.getId(), p.getNome(), p.ehCriador(eu)));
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

    /** Grava já as mudanças pendentes do projeto, para que um erro do banco apareça aqui e possa ser tratado. */
    public void salvarAgora(Projeto projeto) {
        projetos.flush();
    }

    @Transactional(readOnly = true)
    public boolean ehGestor(Projeto projeto, String emailLogado) {
        return projeto.ehGestor(usuario(emailLogado).getId());
    }

    /** Só o CRIADOR edita as informações do projeto. */
    public Projeto editar(Long projetoId, ProjetoForm form, String emailLogado) {
        Projeto projeto = buscar(projetoId, emailLogado);
        if (!podeEditar(projeto, emailLogado)) {
            throw new SemPermissaoException("Só o proprietário do projeto pode editá-lo.");
        }
        prazoNaoPassado(form.prazoFinal(), projeto.getPrazoFinal());
        projeto.editar(form.nome().trim(), textoOuNulo(form.descricao()), form.prazoFinal());
        historico.registrar(projeto, emailLogado, "editou as informações do projeto", false);
        return projeto;
    }

    /** Não aceita prazo que já passou. Ao editar, a data que já estava salva continua valendo (projetos antigos). */
    private void prazoNaoPassado(java.time.LocalDate novo, java.time.LocalDate atual) {
        if (novo != null && !novo.equals(atual) && novo.isBefore(java.time.LocalDate.now(relogio))) {
            throw new RegraDeNegocioException("O prazo final não pode ser uma data que já passou.");
        }
    }

    private Usuario usuario(String email) {
        return usuarios.findByEmail(email).orElseThrow();
    }

    private String textoOuNulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}

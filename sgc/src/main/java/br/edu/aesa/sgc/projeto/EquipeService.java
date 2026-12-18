package br.edu.aesa.sgc.projeto;

import br.edu.aesa.sgc.catalogo.CatalogoService;
import br.edu.aesa.sgc.catalogo.Opcao;
import br.edu.aesa.sgc.catalogo.TipoOpcao;
import br.edu.aesa.sgc.contato.Contato;
import br.edu.aesa.sgc.contato.ContatoRepository;
import br.edu.aesa.sgc.documento.DocumentoRepository;
import br.edu.aesa.sgc.historico.HistoricoService;
import br.edu.aesa.sgc.historico.Visibilidade;
import br.edu.aesa.sgc.tarefa.TarefaRepository;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A equipe do projeto. Há dois jeitos de ter alguém na equipe:
 * - pessoa com login, adicionada pelo e-mail (só o CRIADOR faz isso), que ganha um papel de permissão;
 * - pessoa da agenda particular de um gestor: não tem acesso ao sistema e só quem a cadastrou a vê.
 */
@Service
@Transactional
public class EquipeService {

    public record Linha(Integrante integrante, List<Participacao> papeis, boolean podeMexer) {
        public boolean semAcesso() {
            return integrante.temLogin() && papeis.isEmpty();
        }
    }

    public record Painel(Projeto projeto, List<Linha> linhas, boolean podeEditar, boolean gestor,
                         List<Contato> agendaDisponivel, List<Opcao> funcoesDisponiveis) { }

    public record PainelFuncoes(Projeto projeto, Integrante integrante, List<Opcao> opcoes, Set<Long> escolhidas) { }

    private final ProjetoService projetos;
    private final UsuarioRepository usuarios;
    private final HistoricoService historico;
    private final IntegranteRepository integrantes;
    private final ContatoRepository contatos;
    private final CatalogoService catalogo;
    private final DocumentoRepository documentos;
    private final TarefaRepository tarefas;
    private final SaidaEquipeRepository saidas;
    private final Clock relogio;

    public EquipeService(ProjetoService projetos, UsuarioRepository usuarios, HistoricoService historico,
                         IntegranteRepository integrantes, ContatoRepository contatos, CatalogoService catalogo,
                         DocumentoRepository documentos, TarefaRepository tarefas,
                         SaidaEquipeRepository saidas, Clock relogio) {
        this.saidas = saidas;
        this.relogio = relogio;
        this.projetos = projetos;
        this.usuarios = usuarios;
        this.historico = historico;
        this.integrantes = integrantes;
        this.contatos = contatos;
        this.catalogo = catalogo;
        this.documentos = documentos;
        this.tarefas = tarefas;
    }

    // ---------- tela ----------

    @Transactional(readOnly = true)
    public Painel painel(Long projetoId, String emailLogado) {
        Projeto projeto = projetos.buscar(projetoId, emailLogado);
        Long eu = usuario(emailLogado).getId();
        boolean criador = projeto.temPapel(eu, Papel.CRIADOR);
        boolean gestor = projeto.ehGestor(eu);

        List<Linha> linhas = integrantes.doProjeto(projetoId).stream()
                .filter(i -> i.temLogin() || i.ehContatoDe(eu))
                .map(i -> new Linha(i,
                        i.temLogin() ? projeto.getParticipacoes().stream()
                                .filter(p -> p.getUsuario().getId().equals(i.getUsuario().getId())).toList() : List.of(),
                        gestor))
                .toList();

        Set<Long> jaNaEquipe = projeto.getIntegrantes().stream()
                .filter(i -> i.getContato() != null).map(i -> i.getContato().getId()).collect(Collectors.toSet());
        List<Contato> agenda = gestor
                ? contatos.daAgendaDe(eu).stream().filter(c -> !jaNaEquipe.contains(c.getId())).toList()
                : List.of();
        List<Opcao> funcoes = gestor ? catalogo.disponiveisNoProjeto(TipoOpcao.FUNCAO, projeto, eu) : List.of();
        return new Painel(projeto, linhas, criador, gestor, agenda, funcoes);
    }

    @Transactional(readOnly = true)
    public PainelFuncoes painelFuncoes(Long projetoId, Long integranteId, String emailLogado) {
        Projeto projeto = projetos.buscar(projetoId, emailLogado);
        Long eu = usuario(emailLogado).getId();
        Integrante alvo = integranteEditavel(projeto, integranteId, eu);
        Set<Long> escolhidas = alvo.getFuncoes().stream().map(Opcao::getId).collect(Collectors.toSet());
        return new PainelFuncoes(projeto, alvo, catalogo.disponiveisNoProjeto(TipoOpcao.FUNCAO, projeto, eu), escolhidas);
    }

    // ---------- pessoas com login ----------

    /** Adiciona uma pessoa JÁ cadastrada (pelo e-mail) ao projeto, com um papel de permissão. */
    public void adicionar(Long projetoId, String emailPessoa, Papel papel, String emailLogado) {
        Projeto projeto = criadorDe(projetoId, emailLogado);
        if (papel == null || papel == Papel.CRIADOR) {
            throw new RegraDeNegocioException("Escolha o papel Gestor ou Membro da equipe.");
        }
        String email = emailPessoa == null ? "" : emailPessoa.trim().toLowerCase();
        Usuario pessoa = usuarios.findByEmail(email)
                .orElseThrow(() -> new RegraDeNegocioException("Não existe pessoa cadastrada com este e-mail."));
        projeto.adicionarPessoa(pessoa, papel);
        historico.registrar(projeto, emailLogado, "adicionou " + pessoa.getNome() + " como " + papel.getRotulo(), false);
        salvarComSeguranca(projeto);
    }

    public void removerPapel(Long projetoId, Long participacaoId, String emailLogado) {
        Projeto projeto = criadorDe(projetoId, emailLogado);
        Participacao alvo = projeto.getParticipacoes().stream()
                .filter(p -> participacaoId.equals(p.getId())).findFirst()
                .orElseThrow(() -> new RegraDeNegocioException("Esta participação não existe neste projeto."));
        projeto.removerParticipacao(participacaoId);
        historico.registrar(projeto, emailLogado, "removeu o papel " + alvo.getPapel().getRotulo() + " de " + alvo.getUsuario().getNome(), false);
        Usuario quem = alvo.getUsuario();
        boolean semPapel = projeto.getParticipacoes().stream().noneMatch(p -> p.getUsuario().getId().equals(quem.getId()));
        if (semPapel) {   // perdeu o acesso: o projeto passa a contar como "já participou" na página da pessoa
            saidas.save(SaidaEquipe.deUsuario(projeto, quem, LocalDate.now(relogio)));
        }
    }

    // ---------- pessoas da agenda particular (sem login) ----------

    /** Coloca uma pessoa da própria agenda na equipe. Ela não ganha acesso: só aparece para quem a cadastrou. */
    public void adicionarContato(Long projetoId, Long contatoId, Collection<Long> funcoesIds, String emailLogado) {
        Projeto projeto = gestorDe(projetoId, emailLogado);
        Long eu = usuario(emailLogado).getId();
        Contato contato = contatos.findById(contatoId == null ? -1L : contatoId)
                .filter(c -> c.ehDe(eu))
                .orElseThrow(() -> new RegraDeNegocioException("Pessoa não encontrada na sua agenda."));
        Integrante novo = projeto.adicionarContato(contato);
        novo.definirFuncoes(catalogo.escolher(TipoOpcao.FUNCAO, projeto, eu, funcoesIds));
        historico.registrar(projeto, emailLogado, "colocou " + contato.getNome() + " (da própria agenda) na equipe", Visibilidade.AUTOR);
    }

    public void removerContato(Long projetoId, Long integranteId, String emailLogado) {
        Projeto projeto = gestorDe(projetoId, emailLogado);
        Long eu = usuario(emailLogado).getId();
        Integrante alvo = projeto.integrante(integranteId).filter(i -> i.ehContatoDe(eu))
                .orElseThrow(() -> new RegraDeNegocioException("Esta pessoa não está na sua agenda deste projeto."));
        long docs = documentos.countByDonoId(alvo.getId());
        if (docs > 0) {
            throw new RegraDeNegocioException(alvo.getNome() + " tem " + docs
                    + (docs == 1 ? " documento" : " documentos") + " neste projeto. Exclua os documentos antes.");
        }
        tarefas.soltarResponsavel(alvo.getId());
        saidas.save(SaidaEquipe.deContato(projeto, alvo.getContato(), LocalDate.now(relogio)));
        projeto.removerContato(integranteId);
        historico.registrar(projeto, emailLogado, "tirou " + alvo.getNome() + " da equipe", Visibilidade.AUTOR);
    }

    // ---------- ordem da equipe ----------

    /**
     * Grava a ordem da tabela da equipe, escolhida arrastando. Recebe os ids na ordem nova, só dos integrantes
     * que quem está mexendo enxerga; os outros (agendas de outras pessoas) continuam nos lugares em que estavam.
     */
    public void reordenar(Long projetoId, List<Long> idsNaOrdem, String emailLogado) {
        gestorDe(projetoId, emailLogado);
        Long eu = usuario(emailLogado).getId();
        List<Integrante> atual = integrantes.doProjeto(projetoId);
        List<Integrante> visiveis = atual.stream().filter(i -> i.temLogin() || i.ehContatoDe(eu)).toList();
        java.util.Map<Long, Integrante> porId = visiveis.stream()
                .collect(Collectors.toMap(Integrante::getId, i -> i));
        List<Long> pedidos = idsNaOrdem == null ? List.of() : idsNaOrdem.stream().distinct().toList();
        if (pedidos.size() != visiveis.size() || !porId.keySet().containsAll(pedidos)) {
            throw new RegraDeNegocioException("A equipe mudou enquanto você arrumava. Recarregue a página e tente de novo.");
        }
        java.util.Iterator<Long> novaOrdem = pedidos.iterator();
        for (int i = 0; i < atual.size(); i++) {
            Integrante lugar = atual.get(i);
            Integrante quem = porId.containsKey(lugar.getId()) ? porId.get(novaOrdem.next()) : lugar;
            quem.posicionar(i);
        }
    }

    // ---------- funções (valem para os dois tipos de pessoa) ----------

    public void definirFuncoes(Long projetoId, Long integranteId, Collection<Long> funcoesIds, String emailLogado) {
        Projeto projeto = projetos.buscar(projetoId, emailLogado);
        Long eu = usuario(emailLogado).getId();
        Integrante alvo = integranteEditavel(projeto, integranteId, eu);
        alvo.definirFuncoes(catalogo.escolher(TipoOpcao.FUNCAO, projeto, eu, funcoesIds));
        String nomes = alvo.getFuncoes().isEmpty() ? "nenhuma função"
                : alvo.getFuncoes().stream().map(Opcao::getNome).sorted().collect(Collectors.joining(", "));
        historico.registrar(projeto, emailLogado, "definiu as funções de " + alvo.getNome() + ": " + nomes,
                alvo.getContato() != null ? Visibilidade.AUTOR : Visibilidade.TODOS);
    }

    /** Cria a função no catálogo de quem está mexendo e já a coloca na pessoa, junto com as já marcadas. */
    public void criarFuncao(Long projetoId, Long integranteId, String nome, Collection<Long> funcoesIds, String emailLogado) {
        Projeto projeto = projetos.buscar(projetoId, emailLogado);
        integranteEditavel(projeto, integranteId, usuario(emailLogado).getId());   // confere a permissão antes de criar
        Opcao nova = catalogo.criar(TipoOpcao.FUNCAO, nome, emailLogado);
        List<Long> ids = new java.util.ArrayList<>(funcoesIds == null ? List.of() : funcoesIds);
        ids.add(nova.getId());
        definirFuncoes(projetoId, integranteId, ids, emailLogado);
    }

    // ---------- ficha técnica só deste projeto ----------

    /**
     * Criador e gerentes ajustam o mini currículo e o portfólio de uma pessoa só para este projeto.
     * A conta e o perfil da pessoa não mudam. Campo vazio = a ficha fica sem aquele texto neste projeto.
     */
    public void definirFicha(Long projetoId, Long integranteId, String miniCurriculo, String linkPortfolio,
                             boolean voltarAoDaPessoa, String emailLogado) {
        Projeto projeto = projetos.buscar(projetoId, emailLogado);
        Long eu = usuario(emailLogado).getId();
        if (!projeto.ehGestor(eu)) {
            throw new SemPermissaoException("Só o proprietário e os gestores mexem na ficha técnica.");
        }
        Integrante alvo = integranteEditavel(projeto, integranteId, eu);
        if (voltarAoDaPessoa) {
            alvo.voltarFichaDaPessoa();
            historico.registrar(projeto, emailLogado, "voltou a ficha técnica de " + alvo.getNome() + " para o texto da pessoa",
                    alvo.getContato() != null ? Visibilidade.AUTOR : Visibilidade.TODOS);
            return;
        }
        String mini = miniCurriculo == null ? "" : miniCurriculo.strip();
        String link = linkPortfolio == null ? "" : linkPortfolio.strip();
        if (mini.length() > 1000) {
            throw new RegraDeNegocioException("O mini currículo pode ter no máximo 1.000 caracteres.");
        }
        if (!link.isEmpty() && (link.length() > 300 || !link.matches("^https?://\\S+$"))) {
            throw new RegraDeNegocioException("O link precisa começar com http:// ou https:// (até 300 caracteres).");
        }
        // vazio vira "" (e não nulo) para a ficha deste projeto ficar mesmo sem o texto, sem cair no da pessoa
        alvo.definirFicha(vazioOuTexto(mini, alvo.getMiniCurriculoDaPessoa()), vazioOuTexto(link, alvo.getLinkPortfolioDaPessoa()));
        historico.registrar(projeto, emailLogado, "ajustou a ficha técnica de " + alvo.getNome() + " neste projeto",
                alvo.getContato() != null ? Visibilidade.AUTOR : Visibilidade.TODOS);
    }

    /** Vazio igual ao vazio da pessoa = nada a guardar; vazio quando a pessoa tem texto = "" (apagar só aqui). */
    private static String vazioOuTexto(String digitado, String daPessoa) {
        if (!digitado.isEmpty()) return digitado;
        return daPessoa == null || daPessoa.isBlank() ? daPessoa : "";
    }

    // ---------- regras de quem pode ----------

    /** Quem mexe nas funções: criador ou gerente, de qualquer pessoa da equipe que ele enxerga. */
    private Integrante integranteEditavel(Projeto projeto, Long integranteId, Long eu) {
        Integrante alvo = projeto.integrante(integranteId)
                .orElseThrow(() -> new RegraDeNegocioException("Esta pessoa não está neste projeto."));
        boolean contatoDeOutro = alvo.getContato() != null && !alvo.ehContatoDe(eu);
        if (contatoDeOutro) {
            throw new RegraDeNegocioException("Esta pessoa não está neste projeto.");
        }
        boolean pode = projeto.ehGestor(eu);
        if (!pode) {
            throw new SemPermissaoException("Você não pode mudar as funções desta pessoa.");
        }
        return alvo;
    }

    private Projeto criadorDe(Long projetoId, String emailLogado) {
        Projeto projeto = projetos.buscar(projetoId, emailLogado);
        if (!projetos.podeEditar(projeto, emailLogado)) {
            throw new SemPermissaoException("Só o proprietário do projeto pode mexer na equipe.");
        }
        return projeto;
    }

    private Projeto gestorDe(Long projetoId, String emailLogado) {
        Projeto projeto = projetos.buscar(projetoId, emailLogado);
        if (!projetos.ehGestor(projeto, emailLogado)) {
            throw new SemPermissaoException("Só o proprietário e os gestores podem montar a equipe.");
        }
        return projeto;
    }

    /** Duas pessoas clicando ao mesmo tempo viram uma mensagem amigável em vez de erro 500. */
    private void salvarComSeguranca(Projeto projeto) {
        try {
            projetos.salvarAgora(projeto);
        } catch (DataIntegrityViolationException e) {
            throw new RegraDeNegocioException("Esta pessoa já tem este papel no projeto.");
        }
    }

    private Usuario usuario(String email) {
        return usuarios.findByEmail(email).orElseThrow();
    }
}

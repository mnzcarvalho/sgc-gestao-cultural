package br.edu.aesa.sgc.historico;

import br.edu.aesa.sgc.projeto.Participacao;
import br.edu.aesa.sgc.projeto.ParticipacaoRepository;
import br.edu.aesa.sgc.projeto.Papel;
import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Registra e lista o histórico de acontecimentos dos projetos. */
@Service
@Transactional
public class HistoricoService {

    static final int LIMITE = 100;

    private final EventoRepository eventos;
    private final UsuarioRepository usuarios;
    private final ParticipacaoRepository participacoes;
    private final Clock relogio;

    public HistoricoService(EventoRepository eventos, UsuarioRepository usuarios,
                            ParticipacaoRepository participacoes, Clock relogio) {
        this.eventos = eventos;
        this.usuarios = usuarios;
        this.participacoes = participacoes;
        this.relogio = relogio;
    }

    /**
     * Registra um fato, escrevendo o nome do autor na frente (ex.: "Ana" + "criou o projeto").
     * Participa da transação de quem chamou: se a ação falhar, o registro também some.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(Projeto projeto, String emailAutor, String acao, Visibilidade visibilidade) {
        Usuario autor = usuarios.findByEmail(emailAutor).orElseThrow();
        eventos.save(new Evento(projeto, autor, autor.getNome() + " " + acao, LocalDateTime.now(relogio), visibilidade));
    }

    /** Atalho: restrito = só gestores e o autor; senão toda a equipe. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(Projeto projeto, String emailAutor, String acao, boolean restrito) {
        registrar(projeto, emailAutor, acao, restrito ? Visibilidade.GESTORES : Visibilidade.TODOS);
    }

    @Transactional(readOnly = true)
    public List<Evento> recentes(String emailLogado) {
        Usuario eu = usuarios.findByEmail(emailLogado).orElseThrow();
        Set<Long> todos = new HashSet<>();
        Set<Long> gestor = new HashSet<>();
        for (Participacao pa : participacoes.findDoUsuario(eu.getId())) {
            todos.add(pa.getProjeto().getId());
            if (pa.getPapel() == Papel.CRIADOR || pa.getPapel() == Papel.GERENTE) {
                gestor.add(pa.getProjeto().getId());
            }
        }
        if (todos.isEmpty()) {
            return List.of();
        }
        gestor.add(-1L); // evita lista vazia na consulta
        return eventos.visiveis(todos, gestor, eu.getId(), Visibilidade.TODOS, Visibilidade.GESTORES,
                PageRequest.of(0, LIMITE));
    }
}

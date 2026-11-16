package br.edu.aesa.sgc.projeto;

import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Lista as pessoas que trabalham com quem está logado (só quem divide algum projeto com ele). */
@Service
@Transactional(readOnly = true)
public class PessoaService {

    public record Vinculo(Long projetoId, String projetoNome, Papel papel) { }

    public record Colega(Long id, String nome, String email, List<Vinculo> vinculos) { }

    private final UsuarioRepository usuarios;
    private final ProjetoRepository projetos;
    private final ParticipacaoRepository participacoes;

    public PessoaService(UsuarioRepository usuarios, ProjetoRepository projetos, ParticipacaoRepository participacoes) {
        this.usuarios = usuarios;
        this.projetos = projetos;
        this.participacoes = participacoes;
    }

    public List<Colega> listarColegas(String emailLogado) {
        Usuario eu = usuarios.findByEmail(emailLogado).orElseThrow();
        List<Long> ids = projetos.findDoUsuario(eu.getId()).stream().map(Projeto::getId).toList();
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<Long, Colega> porPessoa = new LinkedHashMap<>();
        for (Participacao pa : participacoes.findDosProjetos(ids)) {
            Usuario u = pa.getUsuario();
            if (u.getId().equals(eu.getId())) {
                continue;
            }
            porPessoa.computeIfAbsent(u.getId(), k -> new Colega(u.getId(), u.getNome(), u.getEmail(), new java.util.ArrayList<>()))
                    .vinculos().add(new Vinculo(pa.getProjeto().getId(), pa.getProjeto().getNome(), pa.getPapel()));
        }
        return porPessoa.values().stream().sorted(Comparator.comparing(c -> c.nome().toLowerCase())).toList();
    }
}

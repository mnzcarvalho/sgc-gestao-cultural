package br.edu.aesa.sgc.catalogo;

import br.edu.aesa.sgc.comum.Texto;
import br.edu.aesa.sgc.documento.DocumentoRepository;
import br.edu.aesa.sgc.projeto.IntegranteRepository;
import br.edu.aesa.sgc.projeto.Papel;
import br.edu.aesa.sgc.projeto.Participacao;
import br.edu.aesa.sgc.projeto.Projeto;
import br.edu.aesa.sgc.projeto.ProjetoNaoEncontradoException;
import br.edu.aesa.sgc.projeto.RegraDeNegocioException;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Funções e categorias de documento. Existem as padrão do sistema (ninguém altera) e as que cada pessoa cria
 * (só quem criou altera ou apaga). Nenhuma opção em uso pode ser apagada.
 */
@Service
@Transactional
public class CatalogoService {

    public record Item(Opcao opcao, boolean editavel, long emUso) { }

    private final OpcaoRepository opcoes;
    private final UsuarioRepository usuarios;
    private final DocumentoRepository documentos;
    private final IntegranteRepository integrantes;

    public CatalogoService(OpcaoRepository opcoes, UsuarioRepository usuarios,
                           DocumentoRepository documentos, IntegranteRepository integrantes) {
        this.opcoes = opcoes;
        this.usuarios = usuarios;
        this.documentos = documentos;
        this.integrantes = integrantes;
    }

    /**
     * O que a pessoa pode escolher dentro de um projeto: as opções padrão, as dela e as do criador do projeto
     * (assim um gerente usa as categorias que o criador montou).
     */
    @Transactional(readOnly = true)
    public List<Opcao> disponiveisNoProjeto(TipoOpcao tipo, Projeto projeto, Long usuarioId) {
        Set<Long> donos = new HashSet<>();
        donos.add(usuarioId);
        for (Participacao pa : projeto.getParticipacoes()) {
            if (pa.getPapel() == Papel.CRIADOR) {
                donos.add(pa.getUsuario().getId());
            }
        }
        return opcoes.visiveis(tipo, donos);
    }

    /** Opções (por id) que realmente podem ser escolhidas, ignorando ids que não existem ou não são visíveis. */
    @Transactional(readOnly = true)
    public List<Opcao> escolher(TipoOpcao tipo, Projeto projeto, Long usuarioId, Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return disponiveisNoProjeto(tipo, projeto, usuarioId).stream().filter(o -> ids.contains(o.getId())).toList();
    }

    @Transactional(readOnly = true)
    public List<Item> minhas(TipoOpcao tipo, String emailLogado) {
        Long eu = usuario(emailLogado).getId();
        return opcoes.visiveis(tipo, Set.of(eu)).stream()
                .map(o -> new Item(o, o.ehDe(eu), emUso(o)))
                .toList();
    }

    public Opcao criar(TipoOpcao tipo, String nome, String emailLogado) {
        Usuario eu = usuario(emailLogado);
        String limpo = nomeValido(nome);
        garantirUnico(tipo, limpo, eu.getId(), null);
        return opcoes.save(new Opcao(limpo, tipo, eu));
    }

    public void renomear(Long opcaoId, String novoNome, String emailLogado) {
        Usuario eu = usuario(emailLogado);
        Opcao opcao = minhaOpcao(opcaoId, eu);
        String limpo = nomeValido(novoNome);
        garantirUnico(opcao.getTipo(), limpo, eu.getId(), opcao.getId());
        opcao.renomear(limpo);
    }

    public void excluir(Long opcaoId, String emailLogado) {
        Usuario eu = usuario(emailLogado);
        Opcao opcao = minhaOpcao(opcaoId, eu);
        long usos = emUso(opcao);
        if (usos > 0) {
            throw new RegraDeNegocioException("\"" + opcao.getNome() + "\" está em uso em " + usos
                    + (usos == 1 ? " lugar" : " lugares") + " e não pode ser apagada.");
        }
        opcoes.delete(opcao);
    }

    private Opcao minhaOpcao(Long opcaoId, Usuario eu) {
        Opcao opcao = opcoes.findById(opcaoId).orElseThrow(ProjetoNaoEncontradoException::new);
        if (opcao.ehPadrao()) {
            throw new RegraDeNegocioException("As opções padrão do sistema não podem ser alteradas.");
        }
        if (!opcao.ehDe(eu.getId())) {
            throw new ProjetoNaoEncontradoException();
        }
        return opcao;
    }

    private long emUso(Opcao opcao) {
        return opcao.getTipo() == TipoOpcao.FUNCAO
                ? integrantes.countByFuncoesId(opcao.getId())
                : documentos.countByCategoriaId(opcao.getId());
    }

    private void garantirUnico(TipoOpcao tipo, String nome, Long usuarioId, Long ignorarId) {
        String chave = Texto.normalizar(nome);
        boolean repetido = opcoes.visiveis(tipo, Set.of(usuarioId)).stream()
                .anyMatch(o -> !o.getId().equals(ignorarId) && Texto.normalizar(o.getNome()).equals(chave));
        if (repetido) {
            throw new RegraDeNegocioException("Já existe " + (tipo == TipoOpcao.FUNCAO ? "uma função" : "uma categoria")
                    + " com este nome.");
        }
    }

    private static String nomeValido(String nome) {
        String limpo = Texto.limpar(nome);
        if (limpo.length() < 2) {
            throw new RegraDeNegocioException("O nome precisa ter pelo menos 2 caracteres.");
        }
        if (limpo.length() > Opcao.TAMANHO_MAXIMO) {
            throw new RegraDeNegocioException("O nome pode ter no máximo " + Opcao.TAMANHO_MAXIMO + " caracteres.");
        }
        return limpo;
    }

    private Usuario usuario(String email) {
        return usuarios.findByEmail(email).orElseThrow();
    }
}

package br.edu.aesa.sgc.documento;

import br.edu.aesa.sgc.comum.SituacaoPrazo;
import br.edu.aesa.sgc.historico.HistoricoService;
import br.edu.aesa.sgc.projeto.*;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Regras dos documentos:
 * - Criador e Gerente (gestores) veem e mexem nos documentos de todos e podem enviar em nome de qualquer pessoa da equipe.
 * - Colaborador só vê, envia, edita e exclui os próprios.
 * - Quem não é do projeto não vê nada (404).
 */
@Service
@Transactional
public class DocumentoService {

    public record Item(Documento documento, SituacaoPrazo situacao) { }

    public record Painel(Projeto projeto, List<Item> itens, boolean gestor, List<Usuario> pessoas) { }

    private final DocumentoRepository documentos;
    private final ProjetoService projetos;
    private final UsuarioRepository usuarios;
    private final ArmazenamentoDeArquivos armazenamento;
    private final Clock relogio;
    private final HistoricoService historico;

    public DocumentoService(DocumentoRepository documentos, ProjetoService projetos, UsuarioRepository usuarios,
                            ArmazenamentoDeArquivos armazenamento, Clock relogio, HistoricoService historico) {
        this.documentos = documentos;
        this.projetos = projetos;
        this.usuarios = usuarios;
        this.armazenamento = armazenamento;
        this.relogio = relogio;
        this.historico = historico;
    }

    @Transactional(readOnly = true)
    public Painel painel(Long projetoId, String emailLogado) {
        Projeto projeto = projetos.buscar(projetoId, emailLogado);
        Usuario eu = eu(emailLogado);
        boolean gestor = projeto.ehGestor(eu.getId());
        LocalDate hoje = LocalDate.now(relogio);
        List<Item> itens = documentos.findByProjetoIdOrderByEnviadoEmDesc(projetoId).stream()
                .filter(d -> gestor || d.getDono().getId().equals(eu.getId()))
                .map(d -> new Item(d, SituacaoPrazo.de(d.getValidade(), hoje)))
                .toList();
        List<Usuario> pessoas = projeto.getParticipacoes().stream().map(Participacao::getUsuario).distinct().toList();
        return new Painel(projeto, itens, gestor, pessoas);
    }

    /** Envia um arquivo. donoId vazio = o próprio usuário logado. */
    public Documento enviar(Long projetoId, Long donoId, String tipo, LocalDate validade,
                            MultipartFile arquivo, String emailLogado) {
        Projeto projeto = projetos.buscar(projetoId, emailLogado);
        Usuario eu = eu(emailLogado);
        Long idDono = donoId == null ? eu.getId() : donoId;
        if (!idDono.equals(eu.getId()) && !projeto.ehGestor(eu.getId())) {
            throw new SemPermissaoException("Você só pode enviar documentos em seu próprio nome.");
        }
        Usuario dono = projeto.getParticipacoes().stream()
                .map(Participacao::getUsuario)
                .filter(u -> u.getId().equals(idDono))
                .findFirst()
                .orElseThrow(() -> new RegraDeNegocioException("A pessoa escolhida não participa deste projeto."));
        String tipoLimpo = tipoValido(tipo);
        String nomeArmazenado = armazenamento.guardar(arquivo);
        Documento salvo = documentos.save(new Documento(projeto, dono, tipoLimpo, nomeOriginal(arquivo), nomeArmazenado,
                arquivo.getContentType(), arquivo.getSize(), validade, LocalDateTime.now(relogio)));
        historico.registrar(projeto, emailLogado, "enviou o documento \"" + tipoLimpo + "\" de " + dono.getNome(), true);
        return salvo;
    }

    @Transactional(readOnly = true)
    public Documento buscar(Long documentoId, String emailLogado) {
        Documento doc = documentos.carregar(documentoId).orElseThrow(ProjetoNaoEncontradoException::new);
        Projeto projeto = projetos.buscar(doc.getProjeto().getId(), emailLogado);
        Usuario eu = eu(emailLogado);
        if (!projeto.ehGestor(eu.getId()) && !doc.getDono().getId().equals(eu.getId())) {
            throw new ProjetoNaoEncontradoException();
        }
        return doc;
    }

    public void editar(Long documentoId, String tipo, LocalDate validade, String emailLogado) {
        Documento doc = buscar(documentoId, emailLogado);
        doc.alterar(tipoValido(tipo), validade);
        historico.registrar(doc.getProjeto(), emailLogado,
                "alterou o documento \"" + doc.getTipo() + "\" de " + doc.getDono().getNome(), true);
    }

    public void excluir(Long documentoId, String emailLogado) {
        Documento doc = buscar(documentoId, emailLogado);
        historico.registrar(doc.getProjeto(), emailLogado,
                "excluiu o documento \"" + doc.getTipo() + "\" de " + doc.getDono().getNome(), true);
        documentos.delete(doc);
        armazenamento.apagar(doc.getNomeArmazenado());
    }

    @Transactional(readOnly = true)
    public Resource arquivo(Documento documento) {
        return armazenamento.abrir(documento.getNomeArmazenado());
    }

    private Usuario eu(String email) {
        return usuarios.findByEmail(email).orElseThrow();
    }

    private static String tipoValido(String tipo) {
        String limpo = tipo == null ? "" : tipo.trim();
        if (limpo.isEmpty()) {
            throw new RegraDeNegocioException("Informe o tipo do documento (ex.: RG, currículo).");
        }
        if (limpo.length() > 80) {
            throw new RegraDeNegocioException("O tipo do documento pode ter no máximo 80 caracteres.");
        }
        return limpo;
    }

    private static String nomeOriginal(MultipartFile arquivo) {
        String nome = arquivo.getOriginalFilename();
        if (nome == null || nome.isBlank()) {
            return "arquivo";
        }
        // só o nome, sem pastas
        return nome.replace('\\', '/').substring(nome.replace('\\', '/').lastIndexOf('/') + 1);
    }
}

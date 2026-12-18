package br.edu.aesa.sgc.edital;

import br.edu.aesa.sgc.comum.SituacaoPrazo;
import br.edu.aesa.sgc.documento.DocumentoRepository;
import br.edu.aesa.sgc.historico.HistoricoService;
import br.edu.aesa.sgc.projeto.*;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Regras dos editais. Todos do projeto veem a lista de editais; só os gestores (criador e gerente)
 * cadastram, editam, excluem e conferem os documentos.
 */
@Service
@Transactional
public class EditalService {

    public record Item(Edital edital, SituacaoPrazo situacao) { }

    public record Lista(Projeto projeto, List<Item> itens, boolean gestor) { }

    public record Detalhe(Edital edital, SituacaoPrazo situacao, Conferencia.Resultado conferencia) { }

    private final EditalRepository editais;
    private final DocumentoRepository documentos;
    private final ProjetoService projetos;
    private final UsuarioRepository usuarios;
    private final Clock relogio;
    private final HistoricoService historico;

    public EditalService(EditalRepository editais, DocumentoRepository documentos, ProjetoService projetos,
                         UsuarioRepository usuarios, Clock relogio, HistoricoService historico) {
        this.editais = editais;
        this.documentos = documentos;
        this.projetos = projetos;
        this.usuarios = usuarios;
        this.relogio = relogio;
        this.historico = historico;
    }

    @Transactional(readOnly = true)
    public Lista listar(Long projetoId, String emailLogado) {
        Projeto projeto = projetos.buscar(projetoId, emailLogado);
        LocalDate hoje = LocalDate.now(relogio);
        List<Item> itens = editais.findByProjetoIdOrderByPrazoInscricaoAsc(projetoId).stream()
                .map(e -> new Item(e, SituacaoPrazo.de(e.getPrazoInscricao(), hoje)))
                .toList();
        return new Lista(projeto, itens, criador(projeto, emailLogado));
    }

    @Transactional(readOnly = true)
    public Projeto projetoParaCadastro(Long projetoId, String emailLogado) {
        return gestorDe(projetoId, emailLogado);
    }

    public Edital criar(Long projetoId, EditalForm form, String emailLogado) {
        Projeto projeto = gestorDe(projetoId, emailLogado);
        prazoNaoPassado(form.prazoInscricao(), null);
        Edital salvo = editais.save(new Edital(projeto, form.nome().trim(), vazioParaNulo(form.orgao()),
                form.prazoInscricao(), vazioParaNulo(form.link()), linhas(form.documentosExigidos())));
        historico.registrar(projeto, emailLogado, "cadastrou o edital \"" + salvo.getNome() + "\"", false);
        return salvo;
    }

    /** Edital visível para quem participa do projeto dele (senão 404). */
    @Transactional(readOnly = true)
    public Edital buscar(Long editalId, String emailLogado) {
        Edital edital = editais.carregar(editalId).orElseThrow(ProjetoNaoEncontradoException::new);
        projetos.buscar(edital.getProjeto().getId(), emailLogado);
        return edital;
    }

    /** Detalhe com a conferência de documentos. A conferência só aparece para gestores. */
    @Transactional(readOnly = true)
    public Detalhe detalhar(Long editalId, String emailLogado) {
        Edital edital = buscar(editalId, emailLogado);
        Projeto projeto = projetos.buscar(edital.getProjeto().getId(), emailLogado);
        Conferencia.Resultado conferencia = null;
        if (gestor(projeto, emailLogado)) {
            Long eu = usuarios.findByEmail(emailLogado).orElseThrow().getId();
            // só entram os documentos que quem está vendo pode ver (contatos de outras agendas ficam de fora)
            conferencia = Conferencia.conferir(edital.getDocumentosExigidos(), edital.getPrazoInscricao(),
                    documentos.findByProjetoIdOrderByEnviadoEmDesc(projeto.getId()).stream()
                            .filter(d -> d.visivelPara(eu, true)).toList());
        }
        return new Detalhe(edital, SituacaoPrazo.de(edital.getPrazoInscricao(), LocalDate.now(relogio)), conferencia);
    }

    public Edital editar(Long editalId, EditalForm form, String emailLogado) {
        Edital edital = editalDeGestor(editalId, emailLogado);
        prazoNaoPassado(form.prazoInscricao(), edital.getPrazoInscricao());
        edital.alterar(form.nome().trim(), vazioParaNulo(form.orgao()), form.prazoInscricao(),
                vazioParaNulo(form.link()), linhas(form.documentosExigidos()));
        historico.registrar(edital.getProjeto(), emailLogado, "editou o edital \"" + edital.getNome() + "\"", false);
        return edital;
    }

    /** Muda a situação da participação no edital e o próximo marco. Só gestores. */
    public Edital acompanhar(Long editalId, StatusInscricao status, String proximaEtapa, LocalDate proximaData,
                             String emailLogado) {
        Edital edital = editalDeGestor(editalId, emailLogado);
        if (status == null) {
            throw new RegraDeNegocioException("Escolha a situação.");
        }
        String etapa = vazioParaNulo(proximaEtapa);
        if (etapa != null && etapa.length() > 120) {
            throw new RegraDeNegocioException("O nome da próxima etapa pode ter até 120 caracteres.");
        }
        if (etapa != null && proximaData == null) {
            throw new RegraDeNegocioException("Informe a data da próxima etapa.");
        }
        StatusInscricao antes = edital.getStatus();
        edital.acompanhar(status, etapa, proximaData);
        if (antes != status) {
            historico.registrar(edital.getProjeto(), emailLogado,
                    "mudou o edital \"" + edital.getNome() + "\" para " + status.getRotulo(), false);
        }
        return edital;
    }

    public Long excluir(Long editalId, String emailLogado) {
        Edital edital = editalDeGestor(editalId, emailLogado);
        historico.registrar(edital.getProjeto(), emailLogado, "excluiu o edital \"" + edital.getNome() + "\"", false);
        editais.delete(edital);
        return edital.getProjeto().getId();
    }

    @Transactional(readOnly = true)
    public Edital editalParaEdicao(Long editalId, String emailLogado) {
        return editalDeGestor(editalId, emailLogado);
    }

    /** Não aceita prazo que já passou. Ao editar, a data que já estava salva continua valendo. */
    private void prazoNaoPassado(LocalDate novo, LocalDate atual) {
        if (novo != null && !novo.equals(atual) && novo.isBefore(LocalDate.now(relogio))) {
            throw new RegraDeNegocioException("O prazo de inscrição não pode ser uma data que já passou.");
        }
    }

    private Edital editalDeGestor(Long editalId, String emailLogado) {
        Edital edital = buscar(editalId, emailLogado);
        gestorDe(edital.getProjeto().getId(), emailLogado);
        return edital;
    }

    private Projeto gestorDe(Long projetoId, String emailLogado) {
        Projeto projeto = projetos.buscar(projetoId, emailLogado);
        if (!criador(projeto, emailLogado)) {
            throw new SemPermissaoException("Só o proprietário do projeto mexe nos editais.");
        }
        return projeto;
    }

    /** Quem pode cadastrar, editar e acompanhar editais: só o criador. */
    public boolean criador(Projeto projeto, String emailLogado) {
        return projeto.ehCriador(usuarios.findByEmail(emailLogado).orElseThrow().getId());
    }

    @Transactional(readOnly = true)
    public boolean podeEditar(Long editalId, String emailLogado) {
        Edital edital = buscar(editalId, emailLogado);
        return criador(projetos.buscar(edital.getProjeto().getId(), emailLogado), emailLogado);
    }

    /** Criador e gerentes veem a conferência de documentos (o gerente cuida dos documentos). */
    private boolean gestor(Projeto projeto, String emailLogado) {
        return projeto.ehGestor(usuarios.findByEmail(emailLogado).orElseThrow().getId());
    }

    /** Uma linha = um documento exigido. Ignora linhas vazias e repetidas. */
    static List<String> linhas(String texto) {
        if (texto == null) {
            return List.of();
        }
        return new LinkedHashSet<>(Arrays.stream(texto.split("\\R"))
                .map(String::trim).filter(s -> !s.isEmpty()).toList()).stream().toList();
    }

    private static String vazioParaNulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}

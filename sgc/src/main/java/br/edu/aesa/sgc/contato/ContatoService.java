package br.edu.aesa.sgc.contato;

import br.edu.aesa.sgc.comum.Texto;
import br.edu.aesa.sgc.documento.DocumentoPessoalRepository;
import br.edu.aesa.sgc.documento.DocumentoRepository;
import br.edu.aesa.sgc.projeto.Integrante;
import br.edu.aesa.sgc.projeto.IntegranteRepository;
import br.edu.aesa.sgc.tarefa.TarefaRepository;
import br.edu.aesa.sgc.projeto.ProjetoNaoEncontradoException;
import br.edu.aesa.sgc.projeto.RegraDeNegocioException;
import br.edu.aesa.sgc.projeto.SaidaEquipeRepository;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Agenda particular de pessoas (sem login). Cada pessoa logada só enxerga e mexe na própria agenda;
 * para qualquer outra, o contato "não existe".
 */
@Service
@Transactional
public class ContatoService {

    public record Item(Contato contato, long projetos, long documentos) { }

    private final ContatoRepository contatos;
    private final UsuarioRepository usuarios;
    private final IntegranteRepository integrantes;
    private final TarefaRepository tarefas;
    private final DocumentoRepository documentos;
    private final SaidaEquipeRepository saidas;
    private final DocumentoPessoalRepository pessoais;
    private final br.edu.aesa.sgc.documento.ArmazenamentoDeArquivos armazenamento;
    private final br.edu.aesa.sgc.historico.HistoricoPessoasService historico;

    public ContatoService(ContatoRepository contatos, UsuarioRepository usuarios,
                          IntegranteRepository integrantes, DocumentoRepository documentos,
                          TarefaRepository tarefas, SaidaEquipeRepository saidas,
                          DocumentoPessoalRepository pessoais,
                          br.edu.aesa.sgc.documento.ArmazenamentoDeArquivos armazenamento,
                          br.edu.aesa.sgc.historico.HistoricoPessoasService historico) {
        this.armazenamento = armazenamento;
        this.historico = historico;
        this.saidas = saidas;
        this.pessoais = pessoais;
        this.contatos = contatos;
        this.usuarios = usuarios;
        this.integrantes = integrantes;
        this.tarefas = tarefas;
        this.documentos = documentos;
    }

    @Transactional(readOnly = true)
    public List<Item> listar(String emailLogado) {
        return contatos.daAgendaDe(usuario(emailLogado).getId()).stream()
                .map(c -> new Item(c, integrantes.countByContatoId(c.getId()), documentos.countByDonoContatoId(c.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public Contato buscar(Long contatoId, String emailLogado) {
        Contato contato = contatos.findById(contatoId).orElseThrow(ProjetoNaoEncontradoException::new);
        if (!contato.ehDe(usuario(emailLogado).getId())) {
            throw new ProjetoNaoEncontradoException();
        }
        return contato;
    }

    public Contato criar(ContatoForm form, String emailLogado) {
        Usuario eu = usuario(emailLogado);
        Contato novo = new Contato(eu, Texto.limpar(form.nome()), vazioParaNulo(form.email()),
                vazioParaNulo(form.telefone()), vazioParaNulo(form.observacao()));
        novo.definirPerfil(vazioParaNulo(form.miniCurriculo()), vazioParaNulo(form.linkPortfolio()));
        Contato salvo = contatos.save(novo);
        historico.registrar(salvo, br.edu.aesa.sgc.historico.RegistroPessoa.Tipo.PERFIL, "criou o perfil de " + salvo.getNome());
        return salvo;
    }

    public void editar(Long contatoId, ContatoForm form, String emailLogado) {
        Contato contato = buscar(contatoId, emailLogado);
        contato.atualizar(Texto.limpar(form.nome()), vazioParaNulo(form.email()),
                vazioParaNulo(form.telefone()), vazioParaNulo(form.observacao()));
        contato.definirPerfil(vazioParaNulo(form.miniCurriculo()), vazioParaNulo(form.linkPortfolio()));
    }

    /** Apaga o contato e o tira dos projetos, mas só se ele não tiver documentos (para ninguém perder arquivos sem querer). */
    public void excluir(Long contatoId, String emailLogado) {
        Contato contato = buscar(contatoId, emailLogado);
        long docs = documentos.countByDonoContatoId(contatoId) + pessoais.countByContatoIdAndExcluidoEmIsNull(contatoId);
        if (docs > 0) {
            throw new RegraDeNegocioException(contato.getNome() + " tem " + docs
                    + (docs == 1 ? " documento" : " documentos") + ". Exclua os documentos antes de apagar a pessoa.");
        }
        historico.registrar(contato, br.edu.aesa.sgc.historico.RegistroPessoa.Tipo.PERFIL, "apagou o perfil de " + contato.getNome());
        apagarLixeira(contatoId);
        List<Integrante> naEquipe = integrantes.findByContatoId(contatoId);
        naEquipe.forEach(i -> tarefas.soltarResponsavel(i.getId()));
        integrantes.deleteAll(naEquipe);
        saidas.apagarDoContato(contatoId);
        contatos.delete(contatos.findById(contatoId).orElseThrow());
    }

    /** O que está na lixeira do perfil vai junto com ele (arquivos apagados só depois de o banco confirmar). */
    private void apagarLixeira(Long contatoId) {
        for (var doc : pessoais.findByContatoIdAndExcluidoEmIsNotNullOrderByExcluidoEmDesc(contatoId)) {
            pessoais.delete(doc);
            String nome = doc.getNomeArmazenado();
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            armazenamento.apagar(nome);
                        }
                    });
        }
        pessoais.flush();
    }

    private Usuario usuario(String email) {
        return usuarios.findByEmail(email).orElseThrow();
    }

    private static String vazioParaNulo(String texto) {
        String limpo = Texto.limpar(texto);
        return limpo.isEmpty() ? null : limpo;
    }
}

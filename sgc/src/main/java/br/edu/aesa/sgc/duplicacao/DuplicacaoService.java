package br.edu.aesa.sgc.duplicacao;

import br.edu.aesa.sgc.edital.Edital;
import br.edu.aesa.sgc.edital.EditalRepository;
import br.edu.aesa.sgc.historico.HistoricoService;
import br.edu.aesa.sgc.historico.Visibilidade;
import br.edu.aesa.sgc.projeto.*;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;

/**
 * Cria um projeto novo a partir de um existente. Quem duplica vira o CRIADOR da cópia (o criador antigo, se for
 * outra pessoa, entra como GERENTE). Documentos nunca são copiados, porque são arquivos pessoais.
 * Ao copiar a equipe, as pessoas com login levam o papel e as funções; das pessoas da agenda particular,
 * só vão as de quem está duplicando (as agendas dos outros continuam privadas).
 * Só gestores (criador e gerente) podem duplicar.
 */
@Service
@Transactional
public class DuplicacaoService {

    private final ProjetoService projetos;
    private final ProjetoRepository projetoRepository;
    private final EditalRepository editais;
    private final UsuarioRepository usuarios;
    private final HistoricoService historico;
    private final br.edu.aesa.sgc.orcamento.OrcamentoService orcamento;

    public DuplicacaoService(ProjetoService projetos, ProjetoRepository projetoRepository,
                             EditalRepository editais, UsuarioRepository usuarios, HistoricoService historico,
                             br.edu.aesa.sgc.orcamento.OrcamentoService orcamento) {
        this.projetos = projetos;
        this.projetoRepository = projetoRepository;
        this.editais = editais;
        this.usuarios = usuarios;
        this.historico = historico;
        this.orcamento = orcamento;
    }

    @Transactional(readOnly = true)
    public Projeto origem(Long projetoId, String emailLogado) {
        Projeto original = projetos.buscar(projetoId, emailLogado);
        if (!projetos.ehGestor(original, emailLogado)) {
            throw new SemPermissaoException("Só o criador e os gerentes podem duplicar o projeto.");
        }
        return original;
    }

    public Projeto duplicar(Long projetoId, String novoNome, boolean copiarEquipe, boolean copiarEditais, String emailLogado) {
        Projeto original = origem(projetoId, emailLogado);
        String nome = novoNome == null ? "" : novoNome.trim();
        if (nome.isEmpty()) {
            throw new RegraDeNegocioException("Informe o nome do novo projeto.");
        }
        if (nome.length() > 120) {
            throw new RegraDeNegocioException("O nome pode ter no máximo 120 caracteres.");
        }
        Usuario eu = usuarios.findByEmail(emailLogado).orElseThrow();

        Projeto copia = new Projeto(nome, original.getDescricao(), null);
        copia.adicionarPessoa(eu, Papel.CRIADOR);
        copia.integranteDoUsuario(eu.getId()).ifPresent(novo ->
                original.integranteDoUsuario(eu.getId()).ifPresent(antigo -> novo.definirFuncoes(antigo.getFuncoes())));

        if (copiarEquipe) {
            for (Participacao pa : original.getParticipacoes()) {
                if (pa.getUsuario().getId().equals(eu.getId())) {
                    continue;
                }
                Papel papel = pa.getPapel() == Papel.CRIADOR ? Papel.GERENTE : pa.getPapel();
                try {
                    copia.adicionarPessoa(pa.getUsuario(), papel);
                } catch (RegraDeNegocioException jaTem) {
                    // a pessoa já entrou com esse papel (ex.: era criadora e gerente ao mesmo tempo)
                }
            }
            for (Integrante antigo : original.getIntegrantes()) {
                if (antigo.getContato() != null) {
                    if (antigo.ehContatoDe(eu.getId())) {
                        copia.adicionarContato(antigo.getContato()).definirFuncoes(antigo.getFuncoes());
                    }
                } else if (!antigo.ehUsuario(eu.getId())) {
                    copia.integranteDoUsuario(antigo.getUsuario().getId())
                            .ifPresent(novo -> novo.definirFuncoes(antigo.getFuncoes()));
                }
            }
        }
        copia = projetoRepository.save(copia);
        orcamento.copiar(original, copia);
        historico.registrar(copia, emailLogado, "criou este projeto a partir de \"" + original.getNome() + "\"", Visibilidade.TODOS);
        historico.registrar(original, emailLogado, "duplicou o projeto como \"" + copia.getNome() + "\"", Visibilidade.TODOS);

        if (copiarEditais) {
            for (Edital e : editais.findByProjetoIdOrderByPrazoInscricaoAsc(original.getId())) {
                editais.save(new Edital(copia, e.getNome(), e.getOrgao(), e.getPrazoInscricao(), e.getLink(),
                        new ArrayList<>(e.getDocumentosExigidos())));
            }
        }
        return copia;
    }
}

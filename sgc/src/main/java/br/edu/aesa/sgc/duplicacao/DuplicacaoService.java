package br.edu.aesa.sgc.duplicacao;

import br.edu.aesa.sgc.edital.Edital;
import br.edu.aesa.sgc.edital.EditalRepository;
import br.edu.aesa.sgc.historico.HistoricoService;
import br.edu.aesa.sgc.projeto.*;
import br.edu.aesa.sgc.usuario.Usuario;
import br.edu.aesa.sgc.usuario.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;

/**
 * Cria um projeto novo a partir de um existente. Quem duplica vira o CRIADOR da cópia (o criador antigo, se for
 * outra pessoa, entra como GERENTE). Documentos nunca são copiados, porque são arquivos pessoais.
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

    public DuplicacaoService(ProjetoService projetos, ProjetoRepository projetoRepository,
                             EditalRepository editais, UsuarioRepository usuarios, HistoricoService historico) {
        this.projetos = projetos;
        this.projetoRepository = projetoRepository;
        this.editais = editais;
        this.usuarios = usuarios;
        this.historico = historico;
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
        }
        copia = projetoRepository.save(copia);
        historico.registrar(copia, emailLogado, "criou este projeto a partir de \"" + original.getNome() + "\"", false);
        historico.registrar(original, emailLogado, "duplicou o projeto como \"" + copia.getNome() + "\"", false);

        if (copiarEditais) {
            for (Edital e : editais.findByProjetoIdOrderByPrazoInscricaoAsc(original.getId())) {
                editais.save(new Edital(copia, e.getNome(), e.getOrgao(), e.getPrazoInscricao(), e.getLink(),
                        new ArrayList<>(e.getDocumentosExigidos())));
            }
        }
        return copia;
    }
}

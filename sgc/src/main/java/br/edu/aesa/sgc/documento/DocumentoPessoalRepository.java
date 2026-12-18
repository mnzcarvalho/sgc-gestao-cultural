package br.edu.aesa.sgc.documento;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface DocumentoPessoalRepository extends JpaRepository<DocumentoPessoal, Long> {

    /** Os documentos ativos do perfil (fora da lixeira). */
    List<DocumentoPessoal> findByContatoIdAndExcluidoEmIsNullOrderByEnviadoEmDesc(Long contatoId);

    /** A lixeira do perfil, do que foi excluído por último para o primeiro. */
    List<DocumentoPessoal> findByContatoIdAndExcluidoEmIsNotNullOrderByExcluidoEmDesc(Long contatoId);

    long countByContatoIdAndExcluidoEmIsNull(Long contatoId);

    /** A lixeira de todos os perfis de um usuário, já com o perfil carregado. */
    @org.springframework.data.jpa.repository.Query("""
            select d from DocumentoPessoal d join fetch d.contato c join fetch d.categoria
            where c.dono.id = :donoId and d.excluidoEm is not null
            order by d.excluidoEm desc, d.id desc
            """)
    List<DocumentoPessoal> lixeiraDoDono(Long donoId);

    /** Tudo o que está na lixeira há mais tempo que o prazo (para apagar de vez). */
    List<DocumentoPessoal> findByExcluidoEmBefore(LocalDateTime limite);
}

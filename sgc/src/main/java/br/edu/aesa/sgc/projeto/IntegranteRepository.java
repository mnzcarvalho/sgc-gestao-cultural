package br.edu.aesa.sgc.projeto;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface IntegranteRepository extends JpaRepository<Integrante, Long> {

    @EntityGraph(attributePaths = {"funcoes"})
    @Query("select i from Integrante i where i.projeto.id = :projetoId "
            + "order by case when i.posicao is null then 1 else 0 end, i.posicao, i.id")
    List<Integrante> doProjeto(Long projetoId);

    @EntityGraph(attributePaths = {"funcoes"})
    @Query("select i from Integrante i where i.projeto.id in :projetoIds order by i.id")
    List<Integrante> dosProjetos(Collection<Long> projetoIds);

    List<Integrante> findByContatoId(Long contatoId);

    /** Quantas pessoas usam esta função (para impedir apagar uma função em uso). */
    long countByFuncoesId(Long opcaoId);

    long countByContatoId(Long contatoId);
}

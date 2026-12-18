package br.edu.aesa.sgc.tarefa;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface TarefaRepository extends JpaRepository<Tarefa, Long> {

    /** Id e título de cada tarefa: base de "/tarefas/montar-o-palco/editar". */
    @org.springframework.data.jpa.repository.Query("select t.id, t.titulo from Tarefa t")
    java.util.List<Object[]> idsETitulos();


    @Query("select t from Tarefa t left join fetch t.responsavel r left join fetch r.usuario left join fetch r.contato "
            + "where t.projeto.id = :projetoId order by t.status, t.posicao, t.id")
    List<Tarefa> doProjeto(Long projetoId);

    List<Tarefa> findByProjetoIdAndStatusOrderByPosicaoAscIdAsc(Long projetoId, StatusTarefa status);

    /** Linhas [projetoId, status, quantidade] para calcular o progresso de vários projetos de uma vez. */
    @Query("select t.projeto.id, t.status, count(t) from Tarefa t where t.projeto.id in :projetoIds group by t.projeto.id, t.status")
    List<Object[]> contagemPorStatus(Collection<Long> projetoIds);

    /** Tarefas abertas com prazo até a data (para os alertas da Home). */
    @Query("select t from Tarefa t join fetch t.projeto where t.projeto.id in :projetoIds and t.status <> 'FEITO' "
            + "and t.prazo is not null and t.prazo <= :ate order by t.prazo")
    List<Tarefa> abertasComPrazoAte(Collection<Long> projetoIds, LocalDate ate);

    long countByResponsavelId(Long integranteId);

    List<Tarefa> findByResponsavelId(Long integranteId);

    /** Quando a pessoa sai da equipe, as tarefas dela ficam sem responsável (em vez de sumirem). */
    default void soltarResponsavel(Long integranteId) {
        findByResponsavelId(integranteId).forEach(Tarefa::soltarResponsavel);
    }
}

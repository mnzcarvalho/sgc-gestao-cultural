package br.edu.aesa.sgc.historico;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface EventoRepository extends JpaRepository<Evento, Long> {

    /**
     * Eventos dos projetos da pessoa. O autor sempre vê os próprios; os de visibilidade GESTORES
     * só aparecem nos projetos em que a pessoa é gestora; os de AUTOR só para o autor.
     */
    @Query("""
            select e from Evento e join fetch e.autor join fetch e.projeto
            where e.projeto.id in :projetoIds
              and (e.autor.id = :usuarioId
                   or e.visibilidade = :todos
                   or (e.visibilidade = :gestores and e.projeto.id in :projetosDeGestor))
            order by e.quando desc, e.id desc
            """)
    List<Evento> visiveis(Collection<Long> projetoIds, Collection<Long> projetosDeGestor, Long usuarioId,
                          Visibilidade todos, Visibilidade gestores, Pageable limite);

    /** Os eventos de um projeto que a pessoa pode ver (mesma regra de cima, para um projeto só). */
    @Query("""
            select e from Evento e join fetch e.autor
            where e.projeto.id = :projetoId
              and (e.autor.id = :usuarioId
                   or e.visibilidade = :todos
                   or (:gestor = true and e.visibilidade = :gestores))
            order by e.quando desc, e.id desc
            """)
    List<Evento> visiveisDoProjeto(Long projetoId, boolean gestor, Long usuarioId,
                                   Visibilidade todos, Visibilidade gestores, Pageable limite);
}

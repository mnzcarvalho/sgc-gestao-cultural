package br.edu.aesa.sgc.historico;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface EventoRepository extends JpaRepository<Evento, Long> {

    /** Eventos dos projetos da pessoa; os restritos só nos projetos em que ela é gestora ou quando ela é a autora. */
    @Query("""
            select e from Evento e join fetch e.autor join fetch e.projeto
            where e.projeto.id in :projetoIds
              and (e.restrito = false or e.projeto.id in :projetosDeGestor or e.autor.id = :usuarioId)
            order by e.quando desc, e.id desc
            """)
    List<Evento> visiveis(Collection<Long> projetoIds, Collection<Long> projetosDeGestor, Long usuarioId, Pageable limite);
}

package br.edu.aesa.sgc.documento;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DocumentoRepository extends JpaRepository<Documento, Long> {

    @EntityGraph(attributePaths = {"dono", "projeto", "categoria"})
    List<Documento> findByProjetoIdOrderByEnviadoEmDesc(Long projetoId);

    @EntityGraph(attributePaths = {"dono", "projeto", "categoria"})
    @Query("select d from Documento d where d.id = :id")
    Optional<Documento> carregar(Long id);

    /** Documentos com validade entre as duas datas (inclui os vencidos recentemente), só dos projetos informados. */
    @EntityGraph(attributePaths = {"dono", "projeto", "categoria"})
    @Query("select d from Documento d where d.projeto.id in :projetoIds and d.validade is not null "
            + "and d.validade >= :de and d.validade <= :ate order by d.validade")
    List<Documento> comValidadeEntre(Collection<Long> projetoIds, LocalDate de, LocalDate ate);

    @EntityGraph(attributePaths = {"dono", "projeto", "categoria"})
    List<Documento> findByDonoIdOrderByEnviadoEmDesc(Long integranteId);

    long countByCategoriaId(Long categoriaId);

    long countByDonoContatoId(Long contatoId);

    long countByDonoId(Long integranteId);
}

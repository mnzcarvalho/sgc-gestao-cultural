package br.edu.aesa.sgc.documento;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface DocumentoRepository extends JpaRepository<Documento, Long> {

    @EntityGraph(attributePaths = {"dono", "projeto"})
    List<Documento> findByProjetoIdOrderByEnviadoEmDesc(Long projetoId);

    @EntityGraph(attributePaths = {"dono", "projeto"})
    @Query("select d from Documento d where d.id = :id")
    java.util.Optional<Documento> carregar(Long id);

    /** Documentos que vencem até a data limite (inclui os já vencidos), só dos projetos informados. */
    @EntityGraph(attributePaths = {"dono", "projeto"})
    @Query("select d from Documento d where d.projeto.id in :projetoIds and d.validade is not null and d.validade <= :limite order by d.validade")
    List<Documento> vencendoAte(Collection<Long> projetoIds, LocalDate limite);
}

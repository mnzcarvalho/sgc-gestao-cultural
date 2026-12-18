package br.edu.aesa.sgc.edital;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EditalRepository extends JpaRepository<Edital, Long> {

    /** Id, projeto e nome de todos os editais: base dos endereços com nome. */
    @Query("select e.id, e.projeto.id, e.nome from Edital e")
    List<Object[]> idsProjetosENomes();


    @EntityGraph(attributePaths = {"projeto", "documentosExigidos"})
    List<Edital> findByProjetoIdOrderByPrazoInscricaoAsc(Long projetoId);

    @EntityGraph(attributePaths = {"projeto", "documentosExigidos"})
    @Query("select e from Edital e where e.id = :id")
    Optional<Edital> carregar(Long id);

    /** Editais dos projetos informados com prazo dentro da janela [de, ate]. */
    @EntityGraph(attributePaths = {"projeto"})
    @Query("select e from Edital e where e.projeto.id in :projetoIds and e.prazoInscricao between :de and :ate order by e.prazoInscricao")
    List<Edital> comPrazoEntre(Collection<Long> projetoIds, LocalDate de, LocalDate ate);

    /** Editais com o próximo marco (resultado, recurso, relatório...) dentro da janela. */
    @EntityGraph(attributePaths = {"projeto"})
    @Query("select e from Edital e where e.projeto.id in :projetoIds and e.proximaData between :de and :ate order by e.proximaData")
    List<Edital> comProximaDataEntre(Collection<Long> projetoIds, LocalDate de, LocalDate ate);
}

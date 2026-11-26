package br.edu.aesa.sgc.editalpe;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EditalPublicoRepository extends JpaRepository<EditalPublico, Long> {

    Optional<EditalPublico> findByFonteAndIdExterno(String fonte, String idExterno);

    List<EditalPublico> findByFonte(String fonte);

    /** Tudo o que ainda está publicado, terminando a partir de uma data (ou sem fim). */
    @Query("select e from EditalPublico e where e.ativo = true and (e.inscricoesAte is null or e.inscricoesAte >= :desde)")
    List<EditalPublico> ativosTerminandoDesde(LocalDateTime desde);

    @Query("select e from EditalPublico e where e.id in :ids")
    List<EditalPublico> porIds(Collection<Long> ids);
}

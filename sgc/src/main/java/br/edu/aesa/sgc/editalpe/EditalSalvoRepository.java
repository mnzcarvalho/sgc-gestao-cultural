package br.edu.aesa.sgc.editalpe;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface EditalSalvoRepository extends JpaRepository<EditalSalvo, Long> {

    Optional<EditalSalvo> findByUsuarioIdAndEditalId(Long usuarioId, Long editalId);

    @Query("select s.edital.id from EditalSalvo s where s.usuario.id = :usuarioId")
    Set<Long> idsSalvos(Long usuarioId);

    /** Salvos com inscrições abertas terminando até a data (para os alertas da Home). */
    @Query("select s from EditalSalvo s join fetch s.edital e where s.usuario.id = :usuarioId and e.ativo = true "
            + "and e.inscricoesAte is not null and e.inscricoesAte >= :agora and e.inscricoesAte <= :ate order by e.inscricoesAte")
    List<EditalSalvo> terminandoEntre(Long usuarioId, LocalDateTime agora, LocalDateTime ate);
}

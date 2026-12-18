package br.edu.aesa.sgc.projeto;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface ArquivamentoRepository extends JpaRepository<Arquivamento, Long> {

    @Query("select a from Arquivamento a join fetch a.projeto where a.usuario.id = :usuarioId")
    List<Arquivamento> doUsuario(Long usuarioId);

    Optional<Arquivamento> findByProjetoIdAndUsuarioId(Long projetoId, Long usuarioId);

    /** Projetos que a pessoa arquivou, com a data de cada um. */
    default Map<Long, LocalDateTime> mapaDoUsuario(Long usuarioId) {
        Map<Long, LocalDateTime> mapa = new HashMap<>();
        doUsuario(usuarioId).forEach(a -> mapa.put(a.getProjeto().getId(), a.getArquivadoEm()));
        return mapa;
    }
}

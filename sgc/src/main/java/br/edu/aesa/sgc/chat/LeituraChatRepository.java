package br.edu.aesa.sgc.chat;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LeituraChatRepository extends JpaRepository<LeituraChat, Long> {

    Optional<LeituraChat> findFirstByUsuarioIdAndProjetoId(Long usuarioId, Long projetoId);

    Optional<LeituraChat> findFirstByUsuarioIdAndParceiroId(Long usuarioId, Long parceiroId);
}

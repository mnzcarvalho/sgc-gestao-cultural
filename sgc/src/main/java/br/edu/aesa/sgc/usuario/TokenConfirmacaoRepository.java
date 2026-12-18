package br.edu.aesa.sgc.usuario;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface TokenConfirmacaoRepository extends JpaRepository<TokenConfirmacao, Long> {

    Optional<TokenConfirmacao> findByTokenHash(String tokenHash);

    Optional<TokenConfirmacao> findFirstByUsuarioIdOrderByCriadoEmDesc(Long usuarioId);

    @Modifying
    @Query("delete from TokenConfirmacao t where t.usuario.id = :usuarioId")
    void apagarDoUsuario(Long usuarioId);
}

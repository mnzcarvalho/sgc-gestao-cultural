package br.edu.aesa.sgc.usuario;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface LoginLembradoRepository extends JpaRepository<LoginLembrado, String> {

    // apaga direto no banco e limpa a memória do JPA, para nenhuma cópia antiga continuar valendo na mesma transação
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from LoginLembrado l where l.email = :email")
    void apagarDoEmail(String email);

    long countByEmail(String email);
}

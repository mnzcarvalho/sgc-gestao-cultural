package br.edu.aesa.sgc.contato;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ContatoRepository extends JpaRepository<Contato, Long> {

    @Query("select c from Contato c where c.dono.id = :donoId order by lower(c.nome)")
    List<Contato> daAgendaDe(Long donoId);

    /** Id e nome dos perfis de um usuário: base de "/pessoas/perfil/seu-biu-do-pife". */
    @Query("select c.id, c.nome from Contato c where c.dono.email = :email")
    List<Object[]> idsENomesDe(@org.springframework.data.repository.query.Param("email") String email);
}

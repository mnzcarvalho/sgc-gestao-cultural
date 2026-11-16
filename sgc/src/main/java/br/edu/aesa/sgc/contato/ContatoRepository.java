package br.edu.aesa.sgc.contato;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ContatoRepository extends JpaRepository<Contato, Long> {

    @Query("select c from Contato c where c.dono.id = :donoId order by lower(c.nome)")
    List<Contato> daAgendaDe(Long donoId);
}

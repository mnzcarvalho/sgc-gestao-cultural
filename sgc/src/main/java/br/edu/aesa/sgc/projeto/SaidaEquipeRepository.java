package br.edu.aesa.sgc.projeto;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface SaidaEquipeRepository extends JpaRepository<SaidaEquipe, Long> {

    @Query("select s from SaidaEquipe s join fetch s.projeto where s.contato.id = :contatoId order by s.saiuEm desc")
    List<SaidaEquipe> doContato(Long contatoId);

    @Query("select s from SaidaEquipe s join fetch s.projeto where s.usuario.id = :usuarioId order by s.saiuEm desc")
    List<SaidaEquipe> doUsuario(Long usuarioId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from SaidaEquipe s where s.contato.id = :contatoId")
    void apagarDoContato(Long contatoId);
}

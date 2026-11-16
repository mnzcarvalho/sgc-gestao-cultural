package br.edu.aesa.sgc.projeto;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface ParticipacaoRepository extends JpaRepository<Participacao, Long> {

    @Query("select pa from Participacao pa join fetch pa.usuario join fetch pa.projeto where pa.projeto.id in :projetoIds")
    List<Participacao> findDosProjetos(Collection<Long> projetoIds);

    @Query("select pa from Participacao pa join fetch pa.projeto where pa.usuario.id = :usuarioId")
    List<Participacao> findDoUsuario(Long usuarioId);
}

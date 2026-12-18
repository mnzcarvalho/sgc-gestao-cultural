package br.edu.aesa.sgc.projeto;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ProjetoRepository extends JpaRepository<Projeto, Long> {

    /** Id e nome de todos os projetos: base dos endereços com nome ("/projetos/festival-frevo"). */
    @Query("select p.id, p.nome from Projeto p")
    List<Object[]> idsENomes();

    /** Projeto, id e nome de cada pessoa com conta na equipe: base de "/projetos/festival/pessoas/marina-albuquerque". */
    @Query("select i.projeto.id, u.id, u.nome from Integrante i join i.usuario u")
    List<Object[]> pessoasDosProjetos();

    /** Projeto, id e nome de cada perfil da agenda na equipe: base de "/projetos/festival/perfis/seu-biu-do-pife". */
    @Query("select i.projeto.id, c.id, c.nome from Integrante i join i.contato c")
    List<Object[]> perfisDosProjetos();


    /** Só devolve projetos em que a pessoa participa (regra: cada um vê apenas os seus). */
    @Query("select p from Projeto p where p.id in (select pa.projeto.id from Participacao pa where pa.usuario.id = :usuarioId) order by lower(p.nome)")
    List<Projeto> findDoUsuario(Long usuarioId);

    /**
     * Busca um projeto pelo id, mas só se a pessoa participa dele; traz a equipe junto.
     * Se a pessoa não participa, o resultado é vazio, como se o projeto não existisse.
     */
    @Query("""
            select distinct p from Projeto p
            join fetch p.participacoes pa join fetch pa.usuario
            where p.id = :projetoId
              and exists (select 1 from Participacao x where x.projeto = p and x.usuario.id = :usuarioId)
            """)
    Optional<Projeto> findVisivel(Long projetoId, Long usuarioId);
}

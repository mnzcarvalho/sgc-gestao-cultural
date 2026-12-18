package br.edu.aesa.sgc.documento;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DocumentoRepository extends JpaRepository<Documento, Long> {

    @EntityGraph(attributePaths = {"dono", "projeto", "categoria"})
    List<Documento> findByProjetoIdOrderByEnviadoEmDesc(Long projetoId);

    @EntityGraph(attributePaths = {"dono", "projeto", "categoria"})
    @Query("select d from Documento d where d.id = :id")
    Optional<Documento> carregar(Long id);

    /** Documentos com validade entre as duas datas (inclui os vencidos recentemente), só dos projetos informados. */
    @EntityGraph(attributePaths = {"dono", "projeto", "categoria"})
    @Query("select d from Documento d where d.projeto.id in :projetoIds and d.validade is not null "
            + "and d.validade >= :de and d.validade <= :ate order by d.validade")
    List<Documento> comValidadeEntre(Collection<Long> projetoIds, LocalDate de, LocalDate ate);

    /** Id, categoria e pessoa de cada documento: base de "/documentos/rg-carla-menezes/editar". */
    @Query("select d.id, d.categoria.nome, coalesce(u.nome, c.nome) from Documento d join d.dono i "
            + "left join i.usuario u left join i.contato c")
    List<Object[]> idsENomes();

    /**
     * Há uma versão mais nova deste documento (mesma pessoa, mesma categoria, mesmo projeto)?
     * Compara com os valores já gravados no banco (que arredonda a hora), nunca com os da memória.
     */
    @Query("select count(n) > 0 from Documento n, Documento d where d.id = :id and n.id <> d.id "
            + "and n.projeto = d.projeto and n.dono = d.dono and n.categoria = d.categoria "
            + "and (n.enviadoEm > d.enviadoEm or (n.enviadoEm = d.enviadoEm and n.id > d.id))")
    boolean temVersaoMaisNova(@org.springframework.data.repository.query.Param("id") Long id);

    default boolean foiRenovado(Documento d) {
        return temVersaoMaisNova(d.getId());
    }

    @EntityGraph(attributePaths = {"dono", "projeto", "categoria"})
    List<Documento> findByDonoIdOrderByEnviadoEmDesc(Long integranteId);

    long countByCategoriaId(Long categoriaId);

    long countByDonoContatoId(Long contatoId);

    long countByDonoId(Long integranteId);

    List<Documento> findByOrigemId(Long documentoPessoalId);
}

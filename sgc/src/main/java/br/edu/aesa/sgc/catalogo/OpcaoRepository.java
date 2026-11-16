package br.edu.aesa.sgc.catalogo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface OpcaoRepository extends JpaRepository<Opcao, Long> {

    /** As opções padrão mais as que pertencem a qualquer um dos donos informados. */
    @Query("select o from Opcao o where o.tipo = :tipo and (o.dono is null or o.dono.id in :donoIds) order by lower(o.nome)")
    List<Opcao> visiveis(TipoOpcao tipo, Collection<Long> donoIds);

    long countByDonoIsNull();
}

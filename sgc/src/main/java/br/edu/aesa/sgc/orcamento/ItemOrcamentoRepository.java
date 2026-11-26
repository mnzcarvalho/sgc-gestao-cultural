package br.edu.aesa.sgc.orcamento;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ItemOrcamentoRepository extends JpaRepository<ItemOrcamento, Long> {

    List<ItemOrcamento> findByProjetoIdOrderByEtapaAscPosicaoAscIdAsc(Long projetoId);

    long countByProjetoIdAndEtapa(Long projetoId, EtapaOrcamento etapa);
}

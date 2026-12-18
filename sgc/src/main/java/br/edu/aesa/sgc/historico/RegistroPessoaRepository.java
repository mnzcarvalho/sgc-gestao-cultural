package br.edu.aesa.sgc.historico;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RegistroPessoaRepository extends JpaRepository<RegistroPessoa, Long> {

    List<RegistroPessoa> findByDonoIdOrderByQuandoDescIdDesc(Long donoId, Pageable limite);
}

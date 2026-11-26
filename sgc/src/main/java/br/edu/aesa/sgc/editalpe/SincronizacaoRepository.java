package br.edu.aesa.sgc.editalpe;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SincronizacaoRepository extends JpaRepository<Sincronizacao, Long> {

    Optional<Sincronizacao> findFirstByFonteOrderByQuandoDesc(String fonte);

    Optional<Sincronizacao> findFirstByOrderByQuandoDesc();

    Optional<Sincronizacao> findFirstBySucessoTrueOrderByQuandoDesc();
}

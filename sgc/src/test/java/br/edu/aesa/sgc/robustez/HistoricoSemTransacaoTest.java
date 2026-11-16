package br.edu.aesa.sgc.robustez;

import br.edu.aesa.sgc.historico.HistoricoService;
import br.edu.aesa.sgc.historico.Visibilidade;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.IllegalTransactionStateException;

import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Esta classe NÃO é @Transactional de propósito: registrar() exige uma transação já aberta (Propagation.MANDATORY),
 * para que o evento nunca fique gravado quando a ação que o gerou falhou.
 */
@SpringBootTest
class HistoricoSemTransacaoTest {

    @Autowired HistoricoService historico;

    @Test
    void registrarForaDeTransacaoLancaExcecao() {
        assertThrows(IllegalTransactionStateException.class,
                () -> historico.registrar(null, "ana@teste.com", "fez algo", Visibilidade.TODOS));
    }

    @Test
    void atalhoComBooleanoTambemExigeTransacao() {
        assertThrows(IllegalTransactionStateException.class,
                () -> historico.registrar(null, "ana@teste.com", "fez algo", true));
    }
}

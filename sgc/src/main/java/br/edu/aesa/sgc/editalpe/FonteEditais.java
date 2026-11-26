package br.edu.aesa.sgc.editalpe;

import java.time.LocalDate;
import java.util.List;

/** Um lugar de onde vêm editais públicos. Nos testes é trocado por uma fonte falsa. */
public interface FonteEditais {

    /** Código curto gravado em cada edital (ex.: MAPA_PE). */
    String codigo();

    /** Nome para mostrar na tela (ex.: Mapa Cultural de Pernambuco). */
    String nome();

    /** Editais cujas inscrições terminam a partir desta data (inclui os futuros e os de fluxo contínuo). */
    List<EditalImportado> buscar(LocalDate terminamDesde);
}

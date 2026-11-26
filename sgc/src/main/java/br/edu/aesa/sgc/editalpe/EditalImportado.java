package br.edu.aesa.sgc.editalpe;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Um edital como veio de uma fonte externa, já convertido para os tipos do sistema (horário de Recife). */
public record EditalImportado(
        String fonte,
        String idExterno,
        String titulo,
        String orgao,
        String descricao,
        List<String> areas,
        String tipo,
        List<String> proponentes,
        LocalDateTime inscricoesDesde,
        LocalDateTime inscricoesAte,
        boolean fluxoContinuo,
        BigDecimal valor,
        Integer vagas,
        String link) {

    public EditalImportado {
        areas = areas == null ? List.of() : List.copyOf(areas);
        proponentes = proponentes == null ? List.of() : List.copyOf(proponentes);
    }
}

package br.edu.aesa.sgc.editalpe;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Leitura do JSON do Mapas Culturais e classificação (mecanismo, abrangência, município). */
class LeitorMapaCulturalTest {

    /** Formato real devolvido por www.mapacultural.pe.gov.br/api/opportunity/find (resumido). */
    static final String AMOSTRA = """
            [{"id":3502,
              "name":"CHAMAMENTO PÚBLICO Nº 006/2026 EDITAL PNAB DE PREMIAÇÃO DE PONTOS E PONTÕES DE CULTURA DE ARCOVERDE",
              "shortDescription":"Premiação de pontos de cultura.",
              "registrationFrom":{"date":"2026-11-13 08:00:00.000000","timezone_type":3,"timezone":"America/Recife"},
              "registrationTo":{"date":"2026-11-27 23:59:00.000000","timezone_type":3,"timezone":"America/Recife"},
              "ownerEntity":{"id":3632,"name":"EDITAL PNAB DE PREMIAÇÃO","@entityType":"project"},
              "owner":{"id":17916067,"name":"PREFEITURA MUNICIPAL DE ARCOVERDE","@entityType":"agent"},
              "parent":null,"vacancies":13,"totalResource":"11384.61",
              "terms":{"tag":[],"area":["Cultura e Desenvolvimento Social","Cultura e Educação"]},
              "registrationProponentTypes":["Pessoa Física","Coletivo"],
              "singleUrl":"https:\\/\\/www.mapacultural.pe.gov.br\\/oportunidade\\/3502\\/",
              "type":{"id":9,"name":"Edital"}},
             {"id":3240,"name":"ARRANJOS REGIONAIS","shortDescription":null,
              "registrationFrom":{"date":"2026-10-01 00:00:00.000000","timezone":"America/Recife"},
              "registrationTo":{"date":"2026-11-27 16:59:00.000000","timezone":"America/Recife"},
              "ownerEntity":{"name":"ARRANJOS REGIONAIS"},
              "owner":{"name":"Secretaria de Cultura do Estado de Pernambuco"},
              "totalResource":null,"terms":{"area":["Outra"]},"type":{"id":9,"name":"Edital"}},
             {"id":77,"name":"Credenciamento Funcultura de pareceristas",
              "registrationTo":{"date":"2111-01-01 00:00:00.000000","timezone":"America/Recife"},
              "owner":{"name":"Fundarpe"},"type":{"id":8,"name":"Programa"}},
             {"id":15,"name":"Edital de Petrolina",
              "registrationTo":{"date":"2026-12-10 23:59:00.000000","timezone":"Etc/GMT+3"},
              "owner":{"name":"Secretaria Executiva de Cultura de Petrolina/PE"}},
             {"name":"Sem id é ignorado"}]
            """;

    final LeitorMapaCultural leitor = new LeitorMapaCultural();

    @Test
    void leCamposDatasValorEProponentes() {
        List<EditalImportado> lista = leitor.ler(AMOSTRA, "MAPA_PE");
        assertEquals(4, lista.size());

        EditalImportado a = lista.get(0);
        assertEquals("3502", a.idExterno());
        assertEquals("PREFEITURA MUNICIPAL DE ARCOVERDE", a.orgao());
        assertEquals(LocalDateTime.of(2026, 11, 27, 23, 59), a.inscricoesAte());
        assertEquals(LocalDateTime.of(2026, 11, 13, 8, 0), a.inscricoesDesde());
        assertEquals(new BigDecimal("11384.61"), a.valor());
        assertEquals(13, a.vagas());
        assertEquals(List.of("Cultura e Desenvolvimento Social", "Cultura e Educação"), a.areas());
        assertEquals(List.of("Pessoa Física", "Coletivo"), a.proponentes());
        assertEquals("https://www.mapacultural.pe.gov.br/oportunidade/3502/", a.link());
        assertEquals("Edital", a.tipo());
        assertFalse(a.fluxoContinuo());
    }

    @Test
    void semValorOuDescricaoFicaNulo() {
        EditalImportado b = leitor.ler(AMOSTRA, "MAPA_PE").get(1);
        assertNull(b.valor());
        assertNull(b.descricao());
        assertEquals("Secretaria de Cultura do Estado de Pernambuco", b.orgao());
    }

    @Test
    void ano2111SignificaFluxoContinuo() {
        EditalImportado c = leitor.ler(AMOSTRA, "MAPA_PE").get(2);
        assertTrue(c.fluxoContinuo());
        assertNull(c.inscricoesAte());
    }

    @Test
    void fluxoContinuoComDataDeFimEncerraNaData() {
        String json = """
                [{"id":3392,"name":"Voz Contra a Violência","isContinuousFlow":true,"hasEndDate":true,
                  "registrationTo":{"date":"2026-10-14 23:29:00.000000","timezone":"America/Recife"}},
                 {"id":5,"name":"Sem fim","isContinuousFlow":true,"hasEndDate":false,
                  "registrationTo":{"date":"2026-10-14 23:29:00.000000","timezone":"America/Recife"}}]
                """;
        List<EditalImportado> l = leitor.ler(json, "MAPA_PE");
        assertFalse(l.get(0).fluxoContinuo());
        assertEquals(LocalDateTime.of(2026, 10, 14, 23, 29), l.get(0).inscricoesAte());
        assertTrue(l.get(1).fluxoContinuo());
        assertNull(l.get(1).inscricoesAte());
    }

    @Test
    void fusoEtcGmtMais3ViraHorarioDeRecife() {
        EditalImportado d = leitor.ler(AMOSTRA, "MAPA_PETROLINA").get(3);
        assertEquals(LocalDateTime.of(2026, 12, 10, 23, 59), d.inscricoesAte());
    }

    @Test
    void respostaQueNaoEhListaViraListaVaziaEJsonQuebradoEhErro() {
        assertTrue(leitor.ler("{\"erro\":1}", "X").isEmpty());
        assertThrows(IllegalStateException.class, () -> leitor.ler("<html>", "X"));
    }

    @Test
    void lePaginasDoCabecalho() {
        assertEquals(3, leitor.paginas("{\"count\":250,\"page\":1,\"limit\":100,\"numPages\":3}"));
        assertEquals(1, leitor.paginas(null));
        assertEquals(1, leitor.paginas("lixo"));
    }

    @Test
    void classificaMecanismoAbrangenciaEMunicipio() {
        List<EditalImportado> lista = leitor.ler(AMOSTRA, "MAPA_PE");
        Classificacao arcoverde = Classificacao.de(lista.get(0));
        assertEquals("PNAB", arcoverde.mecanismo());
        assertEquals("Municipal", arcoverde.abrangencia());
        assertEquals("Arcoverde", arcoverde.municipio());

        Classificacao estado = Classificacao.de(lista.get(1));
        assertEquals("Outro", estado.mecanismo());
        assertEquals("Estadual", estado.abrangencia());
        assertNull(estado.municipio());

        assertEquals("Funcultura", Classificacao.de(lista.get(2)).mecanismo());
        assertEquals("Estadual", Classificacao.de(lista.get(2)).abrangencia());

        Classificacao petrolina = Classificacao.de(leitor.ler(AMOSTRA, "MAPA_PETROLINA").get(3));
        assertEquals("Petrolina", petrolina.municipio());
        assertEquals("Municipal", petrolina.abrangencia());
    }

    @Test
    void prefeituraComHifenPegaSoONomeDaCidade() {
        EditalImportado e = new EditalImportado("MAPA_PE", "1", "Edital", "Prefeitura do Recife - Secretaria de Cultura",
                null, null, null, null, null, null, false, null, null, null);
        assertEquals("Recife", Classificacao.de(e).municipio());
    }

    @Test
    void enderecoDaApiTemOsFiltrosCertos() {
        FonteMapaCultural f = new FonteMapaCultural("MAPA_PE", "Mapa", "https://www.mapacultural.pe.gov.br/", null);
        String url = f.endereco(LocalDate.of(2026, 9, 27), 2);
        assertTrue(url.startsWith("https://www.mapacultural.pe.gov.br/api/opportunity/find?@select="));
        assertTrue(url.contains("registrationTo=GTE(2026-09-27)"));
        assertTrue(url.contains("parent=NULL()&status=EQ(1)&_type=IN(1,8,9,10)"));
        assertTrue(url.contains("@limit=100&@page=2"));
        assertDoesNotThrow(() -> java.net.URI.create(url));
    }
}

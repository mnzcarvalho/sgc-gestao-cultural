package br.edu.aesa.sgc.editalpe;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Lê as oportunidades de uma instância do Mapas Culturais pela API pública (sem login).
 * Só pega o que é edital de verdade: tipos Edital (9), Concurso (10), Programa (8) e Festival (1),
 * publicados (status 1) e de primeiro nível (sem as fases internas).
 */
class FonteMapaCultural implements FonteEditais {

    static final String CAMPOS = "id,name,shortDescription,registrationFrom,registrationTo,singleUrl,type,terms,"
            + "owner.name,ownerEntity.name,totalResource,vacancies,isContinuousFlow,hasEndDate,registrationProponentTypes";
    static final int POR_PAGINA = 100;
    static final int MAX_PAGINAS = 20;

    private final String codigo;
    private final String nome;
    private final String base;
    private final HttpClient http;
    private final LeitorMapaCultural leitor = new LeitorMapaCultural();

    FonteMapaCultural(String codigo, String nome, String base, HttpClient http) {
        this.codigo = codigo;
        this.nome = nome;
        this.base = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
        this.http = http;
    }

    @Override public String codigo() { return codigo; }
    @Override public String nome() { return nome; }

    @Override
    public List<EditalImportado> buscar(LocalDate terminamDesde) {
        List<EditalImportado> todos = new ArrayList<>();
        int total = 1;
        for (int pagina = 1; pagina <= total && pagina <= MAX_PAGINAS; pagina++) {
            HttpResponse<String> r = pedir(endereco(terminamDesde, pagina));
            todos.addAll(leitor.ler(r.body(), codigo));
            total = leitor.paginas(r.headers().firstValue("api-metadata").orElse(null));
        }
        return todos;
    }

    String endereco(LocalDate terminamDesde, int pagina) {
        return base + "/api/opportunity/find?@select=" + CAMPOS
                + "&registrationTo=GTE(" + terminamDesde + ")"
                + "&parent=NULL()&status=EQ(1)&_type=IN(1,8,9,10)"
                + "&@order=registrationTo%20ASC&@limit=" + POR_PAGINA + "&@page=" + pagina;
    }

    private HttpResponse<String> pedir(String url) {
        HttpRequest pedido = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(25))
                .header("Accept", "application/json")
                .header("User-Agent", "SGC-Sistema-de-Gestao-Cultural/1.0 (catalogo de editais)")
                .GET().build();
        try {
            HttpResponse<String> r = http.send(pedido, HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() != 200) {
                throw new IllegalStateException(nome + " respondeu com o código " + r.statusCode());
            }
            return r;
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível falar com " + nome + ": " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Busca em " + nome + " interrompida.", e);
        }
    }
}

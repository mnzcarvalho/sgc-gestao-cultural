package br.edu.aesa.sgc.editalpe;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;

/**
 * Fontes de editais de Pernambuco e a busca automática.
 * - sgc.editais-pe.ativo=false desliga as fontes reais (os testes fazem isso);
 * - sgc.editais-pe.intervalo-horas define de quanto em quanto tempo buscar (padrão: 6 horas).
 * Prosas fica de fora de propósito: o robots.txt do site não permite robôs.
 */
@Configuration
@EnableScheduling
public class EditaisPeConfig {

    @Bean
    List<FonteEditais> fontesEditais(@Value("${sgc.editais-pe.ativo:true}") boolean ativo) {
        if (!ativo) {
            return List.of();
        }
        HttpClient http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        return List.of(
                new FonteMapaCultural("MAPA_PE", "Mapa Cultural de Pernambuco", "https://www.mapacultural.pe.gov.br", http),
                new FonteMapaCultural("MAPA_PAULISTA", "Mapa Cultural de Paulista", "https://mapacultural.paulista.pe.gov.br", http),
                new FonteMapaCultural("MAPA_PETROLINA", "Mapa Cultural de Petrolina", "https://mapacultural.petrolina.pe.gov.br", http));
    }

    /** Busca ao subir o sistema (depois de 20 s) e depois no intervalo configurado. */
    @Bean
    AgendadorEditais agendadorEditais(EditaisPeService service) {
        return new AgendadorEditais(service);
    }

    static class AgendadorEditais {
        private final EditaisPeService service;

        AgendadorEditais(EditaisPeService service) {
            this.service = service;
        }

        @Scheduled(initialDelayString = "${sgc.editais-pe.atraso-inicial-segundos:20}000",
                fixedDelayString = "#{${sgc.editais-pe.intervalo-horas:6} * 3600000}")
        void buscar() {
            service.sincronizarTodas();
        }
    }
}

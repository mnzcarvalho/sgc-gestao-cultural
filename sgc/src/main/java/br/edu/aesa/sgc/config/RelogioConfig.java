package br.edu.aesa.sgc.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/** Relógio do sistema. Existir como "bean" permite fixar a data nos testes. */
@Configuration
public class RelogioConfig {

    @Bean
    Clock relogio() {
        return Clock.system(ZoneId.of("America/Recife"));
    }
}

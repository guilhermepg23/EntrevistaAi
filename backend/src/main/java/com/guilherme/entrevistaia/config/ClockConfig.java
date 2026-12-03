package com.guilherme.entrevistaia.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

// Relógio injetável: quem depende de "hoje" (ex.: MetaTreinoService) recebe um
// Clock fixo nos testes.
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}

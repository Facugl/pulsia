package com.pulsia.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class ClockConfig {

    /** Reloj inyectable: en los tests se reemplaza por uno fijo. */
    @Bean
    public Clock clock(AppProperties props) {
        return Clock.system(props.zoneId());
    }
}

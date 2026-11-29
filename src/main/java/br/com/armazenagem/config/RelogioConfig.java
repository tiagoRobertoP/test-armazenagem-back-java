package br.com.armazenagem.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Toda leitura de data e hora passa por este relógio, para que os testes
 * possam fixar "agora" e simular a virada do dia.
 */
@Configuration
public class RelogioConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}

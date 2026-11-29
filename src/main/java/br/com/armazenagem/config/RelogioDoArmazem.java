package br.com.armazenagem.config;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

import org.springframework.stereotype.Component;

/**
 * Ponto único de leitura de data e hora. Junta o relógio com a zona do armazém,
 * que define o que é "hoje" nas regras de armazenamento.
 */
@Component
public class RelogioDoArmazem {

    private final Clock clock;
    private final ArmazemProperties propriedades;

    public RelogioDoArmazem(Clock clock, ArmazemProperties propriedades) {
        this.clock = clock;
        this.propriedades = propriedades;
    }

    /** Instante atual. O banco guarda microssegundos; truncar mantém a resposta igual ao que foi gravado. */
    public Instant agora() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    /** Dia de hoje na zona do armazém. */
    public LocalDate hoje() {
        return LocalDate.now(clock.withZone(zona()));
    }

    public ZoneId zona() {
        return propriedades.zona();
    }
}

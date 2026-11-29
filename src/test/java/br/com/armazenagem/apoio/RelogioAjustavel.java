package br.com.armazenagem.apoio;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * Relógio dos testes de integração: fica parado em um instante e só anda quando
 * o teste manda. É o que permite simular "amanhã" com a aplicação inteira no ar.
 */
public class RelogioAjustavel extends Clock {

    private volatile Instant agora;

    public RelogioAjustavel(Instant inicio) {
        this.agora = inicio;
    }

    public void ajustar(Instant instante) {
        this.agora = instante;
    }

    public void avancar(Duration duracao) {
        this.agora = this.agora.plus(duracao);
    }

    @Override
    public Instant instant() {
        return agora;
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zona) {
        RelogioAjustavel origem = this;
        return new Clock() {
            @Override
            public Instant instant() {
                return origem.instant();
            }

            @Override
            public ZoneId getZone() {
                return zona;
            }

            @Override
            public Clock withZone(ZoneId outraZona) {
                return origem.withZone(outraZona);
            }
        };
    }
}

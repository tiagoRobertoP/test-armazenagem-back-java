package br.com.armazenagem.config;

import java.time.ZoneId;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configurações do armazém.
 *
 * @param zona zona usada para decidir o que é "hoje" nas regras de armazenamento
 */
@ConfigurationProperties(prefix = "armazem")
public record ArmazemProperties(@DefaultValue("America/Sao_Paulo") ZoneId zona) {
}

package br.com.armazenagem;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ArmazenagemApplication {

    public static void main(String[] args) {
        SpringApplication.run(ArmazenagemApplication.class, args);
    }
}

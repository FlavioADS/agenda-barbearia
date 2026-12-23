package br.com.flavioads.agendabarbearia.config;

import br.com.flavioads.agendabarbearia.domain.ServiceOffering;
import br.com.flavioads.agendabarbearia.repository.ServiceRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;

/** Serviços iniciais, criados apenas se a tabela estiver vazia. */
@Configuration
public class SeedConfig {
    @Bean
    CommandLineRunner seedServices(ServiceRepository services) {
        return args -> {
            if (services.count() == 0) {
                services.save(new ServiceOffering("Corte", 30, new BigDecimal("40.00")));
                services.save(new ServiceOffering("Barba", 20, new BigDecimal("30.00")));
                services.save(new ServiceOffering("Combo", 50, new BigDecimal("60.00")));
            }
        };
    }
}

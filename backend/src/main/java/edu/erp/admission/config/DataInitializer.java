package edu.erp.admission.config;

import edu.erp.admission.model.*;
import edu.erp.admission.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DataInitializer {
    @Bean
    CommandLineRunner seedDomains(DomainRepository domains, RollNumberCounterRepository counters) {
        return args -> {
            seed(domains, counters, "IMT-CSE", "iM.Tech CSE", "IMT");
            seed(domains, counters, "MTECH-ECE", "M.Tech ECE", "MSE");
            seed(domains, counters, "MTECH-CSE", "M.Tech CSE", "MSC");
        };
    }
    private void seed(DomainRepository domains, RollNumberCounterRepository counters, String code, String name, String prefix) {
        Domain d = domains.findAll().stream().filter(x -> x.getCode().equals(code)).findFirst()
            .orElseGet(() -> domains.save(new Domain(code, name, prefix)));
        if (counters.findByDomainId(d.getId()).isEmpty()) counters.save(new RollNumberCounter(d, 1));
    }
}

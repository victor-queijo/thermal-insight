package br.com.thermalinsight;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ThermalInsightApplication {
    public static void main(String[] args) {
        SpringApplication.run(ThermalInsightApplication.class, args);
    }
}

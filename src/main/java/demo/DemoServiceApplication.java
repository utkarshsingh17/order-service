package demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * A deliberately simple Spring Boot service, built to be watched.
 *
 * <p>It exists so pop has a second, real JVM to investigate — one whose heap, threads and latency
 * can be pushed into unhealthy territory on demand, so the investigator's findings can be seen
 * firing rather than taken on trust.
 */
@SpringBootApplication
public class DemoServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(DemoServiceApplication.class, args);
    }
}

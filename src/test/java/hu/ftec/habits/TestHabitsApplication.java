package hu.ftec.habits;

import org.springframework.boot.SpringApplication;

/**
 * Az alkalmazás indítása Testcontainers PostgreSQL-lel, Docker Compose nélkül:
 * ./mvnw spring-boot:test-run
 */
public class TestHabitsApplication {

    public static void main(String[] args) {
        SpringApplication.from(HabitsApplication::main).with(TestcontainersConfiguration.class).run(args);
    }

}

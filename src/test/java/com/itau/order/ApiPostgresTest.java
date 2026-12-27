package com.itau.order;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Roda os mesmos testes da API em um PostgreSQL de verdade. Sem Docker, é ignorado. */
@Testcontainers(disabledWithoutDocker = true)
@Import(ApiPostgresTest.Banco.class)
class ApiPostgresTest extends ApiTest {

    /** Um contêiner por contexto, então cada teste começa com o banco limpo. */
    @TestConfiguration(proxyBeanMethods = false)
    static class Banco {
        @Bean
        @ServiceConnection
        PostgreSQLContainer postgres() {
            return new PostgreSQLContainer("postgres:15-alpine");
        }
    }
}

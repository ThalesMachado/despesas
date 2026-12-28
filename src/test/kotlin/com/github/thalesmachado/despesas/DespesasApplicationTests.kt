package com.github.thalesmachado.despesas

import org.assertj.core.api.Assertions.assertThat
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.testcontainers.containers.PostgreSQLContainer
import javax.sql.DataSource

@TestConfiguration(proxyBeanMethods = false)
class PostgresTestConfiguration {
    @Bean
    @ServiceConnection
    fun postgres() = PostgreSQLContainer<Nothing>("postgres:16-alpine")
}

@SpringBootTest
@Import(PostgresTestConfiguration::class)
class DespesasApplicationTests @Autowired constructor(
    private val flyway: Flyway,
    private val jdbc: JdbcTemplate,
    private val dataSource: DataSource,
) {
    @Test
    fun `application starts on PostgreSQL with UTC and no pending migrations`() {
        assertThat(jdbc.queryForObject("SHOW TIME ZONE", String::class.java)).isEqualTo("UTC")
        assertThat(jdbc.queryForObject("SELECT version()", String::class.java)).startsWith("PostgreSQL 16.")
        assertThat(flyway.info().pending()).isEmpty()
        flyway.validate()
    }

    @Test
    fun `Flyway applies a test migration once and preserves data on rerun`() {
        val smoke = Flyway.configure()
            .dataSource(dataSource)
            .schemas("flyway_smoke")
            .locations("classpath:flyway-smoke")
            .load()

        assertThat(smoke.migrate().migrationsExecuted).isEqualTo(1)
        jdbc.update("INSERT INTO flyway_smoke.marcador (id) VALUES (1)")
        assertThat(smoke.migrate().migrationsExecuted).isZero()
        smoke.validate()
        assertThat(jdbc.queryForObject("SELECT id FROM flyway_smoke.marcador", Int::class.java)).isEqualTo(1)
    }
}

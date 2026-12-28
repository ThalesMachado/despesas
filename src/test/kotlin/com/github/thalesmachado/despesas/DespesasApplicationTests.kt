package com.github.thalesmachado.despesas

import org.assertj.core.api.Assertions.assertThat
import org.flywaydb.core.Flyway
import org.flywaydb.core.api.FlywayException
import org.junit.jupiter.api.Assertions.assertThrows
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

    @Test
    fun `upgrade de V6 para V12 preserva o calendario e permite lancamentos`() {
        fun migrar(versao: String) = Flyway.configure().dataSource(dataSource)
            .schemas("upgrade_orcamento").target(versao).load().migrate().migrationsExecuted

        assertThat(migrar("6")).isEqualTo(6)
        jdbc.update("INSERT INTO upgrade_orcamento.usuario (nome) VALUES ('Teste')")
        jdbc.update("INSERT INTO upgrade_orcamento.cenario (usuario_id, nome, tipo) SELECT id, 'A', 'PRINCIPAL' FROM upgrade_orcamento.usuario")
        jdbc.update(
            """
            INSERT INTO upgrade_orcamento.ciclo (usuario_id, cenario_id, competencia, inicio, virada)
            SELECT usuario_id, id, '2027-01-01', '2026-12-28', '2027-01-28' FROM upgrade_orcamento.cenario
            """.trimIndent(),
        )
        assertThat(migrar("12")).isEqualTo(6)
        assertThat(jdbc.update(
            """
            INSERT INTO upgrade_orcamento.entrada (usuario_id, cenario_id, ciclo_id, descricao, valor_previsto)
            SELECT usuario_id, cenario_id, id, 'Salário', 1000 FROM upgrade_orcamento.ciclo
            """.trimIndent(),
        )).isEqualTo(1)
        assertThat(migrar("12")).isZero()
        assertThat(jdbc.queryForObject("SELECT count(*) FROM upgrade_orcamento.entrada", Int::class.java)).isEqualTo(1)
    }

    @Test
    fun `upgrade de V12 para V14 permite investir usando um ciclo existente`() {
        fun migrar(versao: String) = Flyway.configure().dataSource(dataSource)
            .schemas("upgrade_metas").target(versao).load().migrate().migrationsExecuted

        assertThat(migrar("12")).isEqualTo(12)
        jdbc.update("INSERT INTO upgrade_metas.usuario (nome) VALUES ('Teste')")
        jdbc.update(
            """
            INSERT INTO upgrade_metas.cenario (usuario_id, nome, tipo)
            SELECT id, 'A', 'PRINCIPAL' FROM upgrade_metas.usuario
            """.trimIndent(),
        )
        jdbc.update(
            """
            INSERT INTO upgrade_metas.ciclo (usuario_id, cenario_id, competencia, inicio, virada, estado)
            SELECT usuario_id, id, '2027-01-01', '2026-12-28', '2027-01-28', 'ABERTO'
            FROM upgrade_metas.cenario
            """.trimIndent(),
        )
        assertThat(migrar("14")).isEqualTo(2)
        jdbc.update(
            """
            INSERT INTO upgrade_metas.objetivo (usuario_id, nome, valor_alvo)
            SELECT id, 'Viagem', 5000 FROM upgrade_metas.usuario
            """.trimIndent(),
        )
        assertThat(jdbc.update(
            """
            INSERT INTO upgrade_metas.aporte (usuario_id, ciclo_id, objetivo_id, valor, estado, confirmado_em)
            SELECT c.usuario_id, c.id, o.id, 600, 'CONFIRMADO', '2027-01-10'
            FROM upgrade_metas.ciclo c JOIN upgrade_metas.objetivo o ON o.usuario_id = c.usuario_id
            """.trimIndent(),
        )).isEqualTo(1)
        assertThat(migrar("14")).isZero()
        assertThat(jdbc.queryForObject("SELECT count(*) FROM upgrade_metas.aporte", Int::class.java)).isEqualTo(1)
        assertThat(jdbc.queryForObject(
            """
            SELECT count(*) FROM information_schema.tables
            WHERE table_schema = 'upgrade_metas' AND table_name <> 'flyway_schema_history'
            """.trimIndent(), Int::class.java,
        )).isEqualTo(19)
    }

    @Test
    fun `upgrade V14 para V17 preserva registros e aplica regras no schema correto`() {
        fun migrar(versao: String) = Flyway.configure().dataSource(dataSource)
            .schemas("upgrade_integridade").target(versao).load().migrate().migrationsExecuted

        assertThat(migrar("14")).isEqualTo(14)
        jdbc.update("INSERT INTO upgrade_integridade.usuario (nome) VALUES ('Teste')")
        jdbc.update(
            """
            INSERT INTO upgrade_integridade.cenario (usuario_id, nome, tipo)
            SELECT id, 'A', 'PRINCIPAL' FROM upgrade_integridade.usuario
            """.trimIndent(),
        )
        jdbc.update(
            """
            INSERT INTO upgrade_integridade.ciclo (usuario_id, cenario_id, competencia, inicio, virada, cota_total)
            SELECT usuario_id, id, '2027-01-01', '2026-12-28', '2027-01-28', 150 FROM upgrade_integridade.cenario
            """.trimIndent(),
        )
        assertThat(migrar("17")).isEqualTo(3)
        jdbc.update(
            """
            INSERT INTO upgrade_integridade.evento_ciclo (usuario_id, ciclo_id, estado_anterior, estado_novo, motivo)
            SELECT usuario_id, id, estado, 'ABERTO', 'Teste' FROM upgrade_integridade.ciclo
            """.trimIndent(),
        )
        assertThat(migrar("17")).isZero()
        assertThat(jdbc.queryForObject(
            "SELECT estado = 'ABERTO' AND cota_total = 150 FROM upgrade_integridade.ciclo", Boolean::class.java,
        )).isTrue()
    }

    @Test
    fun `V16 bloqueia legado inconsistente e permite retomar apos conciliacao`() {
        fun migrar(versao: String) = Flyway.configure().dataSource(dataSource)
            .schemas("legado").target(versao).load().migrate().migrationsExecuted

        migrar("14")
        jdbc.update("INSERT INTO legado.usuario (nome) VALUES ('Teste')")
        jdbc.update("INSERT INTO legado.cenario (usuario_id, nome, tipo) SELECT id, 'A', 'PRINCIPAL' FROM legado.usuario")
        jdbc.update(
            """
            INSERT INTO legado.ciclo (usuario_id, cenario_id, competencia, inicio, virada)
            SELECT usuario_id, id, mes, mes, mes + interval '1 month'
            FROM legado.cenario CROSS JOIN (VALUES (DATE '2027-01-01'), (DATE '2027-02-01')) AS meses(mes)
            """.trimIndent(),
        )
        jdbc.update(
            """
            INSERT INTO legado.transferencia (usuario_id, cenario_id, origem_id, destino_id, valor)
            SELECT a.usuario_id, a.cenario_id, a.id, b.id, 100
            FROM legado.ciclo a JOIN legado.ciclo b ON a.competencia > b.competencia
            """.trimIndent(),
        )
        val erro = assertThrows(FlywayException::class.java) { migrar("17") }
        assertThat(erro).hasStackTraceContaining("transferências em ordem inversa")
        assertThat(jdbc.queryForObject(
            "SELECT max(version::int) FROM legado.flyway_schema_history WHERE type = 'SQL'", Int::class.java,
        )).isEqualTo(15)
        assertThat(jdbc.update("UPDATE legado.transferencia SET origem_id = destino_id, destino_id = origem_id")).isEqualTo(1)
        assertThat(migrar("17")).isEqualTo(2)
        assertThat(jdbc.queryForObject("SELECT valor = 100 FROM legado.transferencia", Boolean::class.java)).isTrue()
    }
}

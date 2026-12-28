package com.github.thalesmachado.despesas

import org.assertj.core.api.Assertions.assertThat
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionTemplate
import java.sql.SQLException
import javax.sql.DataSource

@SpringBootTest
@Import(PostgresTestConfiguration::class)
@Transactional
class ContasMigrationTests @Autowired constructor(
    private val jdbc: JdbcTemplate,
    private val tx: TransactionTemplate,
    private val dataSource: DataSource,
) {
    private fun usuario(slug: String? = null) = jdbc.queryForObject(
        "INSERT INTO usuario (nome, slug) VALUES ('Teste', ?) RETURNING id",
        Long::class.java, slug,
    )!!

    private fun principal(id: Long, nome: String = "Principal") = jdbc.queryForObject(
        "INSERT INTO cenario (usuario_id, nome, tipo) VALUES (?, ?, 'PRINCIPAL') RETURNING id",
        Long::class.java, id, nome,
    )!!

    private fun credencial(id: Long, email: String) = jdbc.update(
        "INSERT INTO credencial (usuario_id, email, senha_hash) VALUES (?, ?, 'hash-de-teste')",
        id, email,
    )

    private fun conta(email: String): Long {
        val id = usuario()
        jdbc.update("INSERT INTO preferencia_usuario (usuario_id) VALUES (?)", id)
        principal(id)
        credencial(id, email)
        return id
    }

    private fun simular(id: Long, origem: Long) = jdbc.update(
        """
        INSERT INTO cenario (usuario_id, nome, tipo, origem_id, competencia_inicial,
                             competencia_final, copiado_em, base_inicial)
        VALUES (?, 'Teste', 'SIMULACAO', ?, '2027-01-01', '2027-02-01', now(), '{"versao":1}')
        """.trimIndent(), id, origem,
    )

    private fun rejeita(sqlState: String, operation: () -> Unit) {
        val error = assertThrows(DataIntegrityViolationException::class.java) { operation() }
        assertThat((error.mostSpecificCause as SQLException).sqlState).isEqualTo(sqlState)
    }

    @Test
    fun `duas contas podem ter os mesmos nomes de cenario e slugs nulos`() {
        val a = conta("a@example.org")
        val b = conta("b@example.org")
        for (id in listOf(a, b)) {
            val origem = jdbc.queryForObject("SELECT id FROM cenario WHERE usuario_id = ?", Long::class.java, id)!!
            simular(id, origem)
            assertThat(jdbc.queryForList("SELECT nome FROM cenario WHERE usuario_id = ?", String::class.java, id))
                .containsExactlyInAnyOrder("Principal", "Teste")
        }
        assertThat(jdbc.queryForObject("SELECT count(DISTINCT public_id) FROM cenario", Int::class.java)).isEqualTo(4)
    }

    @Test
    fun `nao permite copiar cenario de outra conta`() {
        val origem = principal(usuario())
        val outro = usuario()
        rejeita("23503") { simular(outro, origem) }
    }

    @Test
    fun `nao permite trocar a origem de uma simulacao para outro titular`() {
        val id = usuario()
        simular(id, principal(id))
        val externa = principal(usuario())
        rejeita("23514") {
            jdbc.update("UPDATE cenario SET origem_id = ? WHERE usuario_id = ? AND tipo = 'SIMULACAO'", externa, id)
        }
    }

    @Test
    fun `principal nao aceita campos de copia`() {
        val id = principal(usuario())
        rejeita("23514") { jdbc.update("UPDATE cenario SET copiado_em = now() WHERE id = ?", id) }
    }

    @Test
    fun `nao permite segundo principal mesmo com outro nome`() {
        val id = usuario()
        principal(id)
        rejeita("23505") { principal(id, "Outro") }
    }

    @ParameterizedTest
    @ValueSource(strings = [
        "origem_id = id", "competencia_final = '2026-12-01'", "competencia_inicial = '2027-01-02'",
        "base_inicial = '{}'", "base_inicial = '{\"versao\":null}'", "copiado_em = NULL",
    ])
    fun `valida consistencia da simulacao`(alteracao: String) {
        val id = usuario()
        simular(id, principal(id))
        rejeita("23514") { jdbc.update("UPDATE cenario SET $alteracao WHERE tipo = 'SIMULACAO'") }
    }

    @Test
    fun `slug unico quando informado`() {
        usuario("conta-teste")
        rejeita("23505") { usuario("conta-teste") }
    }

    @Test
    fun `apenas uma credencial por titular`() {
        val id = conta("a@example.org")
        rejeita("23505") { credencial(id, "b@example.org") }
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    fun `email duplicado desfaz todo o provisionamento`() {
        val tabelas = listOf("usuario", "credencial", "preferencia_usuario", "cenario")
        fun contagens() = tabelas.map { jdbc.queryForObject("SELECT count(*) FROM $it", Long::class.java) }
        val antes = contagens()
        rejeita("23505") {
            tx.executeWithoutResult {
                conta("  Teste@example.org ")
                conta("teste@example.org")
            }
        }
        assertThat(contagens()).isEqualTo(antes)
    }

    @Test
    fun `aplica preferencias iniciais e rejeita dia oito`() {
        val id = conta("a@example.org")
        val defaults = jdbc.queryForMap("SELECT * FROM preferencia_usuario WHERE usuario_id = ?", id)
        assertThat(defaults).containsEntry("moeda", "BRL").containsEntry("idioma", "pt-BR")
            .containsEntry("fuso_horario", "America/Sao_Paulo").containsEntry("tema", "SYSTEM")
            .containsEntry("dia_inicio_semana", 1).containsEntry("ocultar_valores", false)
        rejeita("23514") { jdbc.update("UPDATE preferencia_usuario SET dia_inicio_semana = 8 WHERE usuario_id = ?", id) }
    }

    @Test
    fun `historico preserva o fuso e aceita hosts IPv4 e IPv6 mas nao redes`() {
        val id = conta("a@example.org")
        fun login(ip: String) = jdbc.update(
            """
            INSERT INTO historico_login (usuario_id, dispositivo, ip, fuso_horario, origem_fuso)
            SELECT usuario_id, 'Teste', ?::inet, fuso_horario, 'CONTA' FROM preferencia_usuario WHERE usuario_id = ?
            """.trimIndent(), ip, id,
        )
        login("192.0.2.1")
        login("2001:db8::1")
        jdbc.update("UPDATE preferencia_usuario SET fuso_horario = 'UTC' WHERE usuario_id = ?", id)
        assertThat(jdbc.queryForList("SELECT fuso_horario FROM historico_login WHERE usuario_id = ?", String::class.java, id))
            .containsExactly("America/Sao_Paulo", "America/Sao_Paulo")
        rejeita("23514") { login("192.0.2.0/24") }
    }

    @Test
    fun `idempotencia separa titulares e operacoes`() {
        fun registrar(id: Long, operacao: String) = jdbc.update(
            "INSERT INTO idempotencia (usuario_id, operacao, chave, resumo_pedido, resultado) VALUES (?, ?, 'k', 'r', '{}')",
            id, operacao,
        )
        val id = usuario()
        registrar(id, "A")
        registrar(usuario(), "A")
        registrar(id, "B")
        rejeita("23505") { registrar(id, "A") }
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    fun `atualiza V1 para V2 sem perder dados nem reaplicar scripts`() {
        fun migrar(versao: String) = Flyway.configure().dataSource(dataSource)
            .schemas("upgrade_contas").target(versao).load().migrate().migrationsExecuted

        assertThat(migrar("1")).isEqualTo(1)
        jdbc.update("INSERT INTO upgrade_contas.usuario (nome) VALUES ('Teste')")
        assertThat(migrar("2")).isEqualTo(1)
        assertThat(migrar("2")).isZero()
        assertThat(jdbc.queryForObject("SELECT nome FROM upgrade_contas.usuario", String::class.java)).isEqualTo("Teste")
        assertThat(jdbc.queryForObject(
            "SELECT count(*) FROM information_schema.tables WHERE table_schema = 'upgrade_contas' AND table_name <> 'flyway_schema_history'",
            Int::class.java,
        )).isEqualTo(6)
    }
}

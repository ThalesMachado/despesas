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
import org.springframework.dao.DataAccessException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.sql.SQLException
import javax.sql.DataSource

@SpringBootTest
@Import(PostgresTestConfiguration::class)
@Transactional
class CalendarioMigrationTests @Autowired constructor(
    private val jdbc: JdbcTemplate,
    private val dataSource: DataSource,
) {
    private fun id(sql: String, vararg args: Any) =
        jdbc.queryForObject("$sql RETURNING id", Long::class.java, *args)!!

    private fun usuario() = id("INSERT INTO usuario (nome) VALUES ('Teste')")

    private fun principal(u: Long) = id(
        "INSERT INTO cenario (usuario_id, nome, tipo) VALUES (?, 'Principal', 'PRINCIPAL')", u,
    )

    private fun cartao(u: Long, dia: Int = 31) = id(
        "INSERT INTO cartao (usuario_id, nome, grupo_relatorio, dia_virada_padrao) VALUES (?, 'A', 'Grupo', ?)", u, dia,
    )

    private fun ciclo(u: Long, c: Long, mes: String = "2027-01-01") = id(
        """
        INSERT INTO ciclo (usuario_id, cenario_id, competencia, inicio, virada)
        VALUES (?, ?, ?::date, ?::date - 1, ?::date + interval '1 month' - interval '1 day')
        """.trimIndent(), u, c, mes, mes, mes,
    )

    private fun janela(u: Long, c: Long, ciclo: Long, cartao: Long, inicio: String, fim: String) = jdbc.update(
        """
        INSERT INTO janela_cartao (usuario_id, cenario_id, ciclo_id, cartao_id, inicio, fim_exclusivo)
        VALUES (?, ?, ?, ?, ?::date, ?::date)
        """.trimIndent(), u, c, ciclo, cartao, inicio, fim,
    )

    private fun rejeita(estado: String, bloco: () -> Unit) {
        val erro = assertThrows(DataAccessException::class.java) { bloco() }
        assertThat((erro.mostSpecificCause as SQLException).sqlState).isEqualTo(estado)
    }

    @Test
    fun `categoria tem nome unico por titular`() {
        val u = usuario()
        val sql = "INSERT INTO categoria (usuario_id, nome) VALUES (?, 'Casa')"
        jdbc.update(sql, u)
        jdbc.update(sql, usuario())
        rejeita("23505") { jdbc.update(sql, u) }
    }

    @Test
    fun `cartao tem nome unico por titular`() {
        val u = usuario()
        cartao(u, 1)
        cartao(usuario())
        rejeita("23505") { cartao(u) }
    }

    @ParameterizedTest
    @ValueSource(ints = [0, 32])
    fun `virada fora dos limites`(dia: Int) {
        val u = usuario()
        rejeita("23514") { cartao(u, dia) }
    }

    @Test
    fun `ciclo exige cenario do titular`() {
        val c = principal(usuario())
        val outro = usuario()
        rejeita("23503") { ciclo(outro, c) }
    }

    @Test
    fun `mes e unico no cenario e independente na simulacao`() {
        val u = usuario()
        val c = principal(u)
        val sim = id(
            """
            INSERT INTO cenario (usuario_id, nome, tipo, origem_id, competencia_inicial,
                                 competencia_final, copiado_em, base_inicial)
            VALUES (?, 'Sim', 'SIMULACAO', ?, '2027-01-01', '2027-02-01', now(), '{"versao":1}')
            """.trimIndent(), u, c,
        )
        val card = cartao(u)
        for (cenario in listOf(c, sim)) {
            janela(u, cenario, ciclo(u, cenario), card, "2026-12-31", "2027-01-31")
        }
        rejeita("23505") { ciclo(u, c) }
    }

    @ParameterizedTest
    @ValueSource(strings = [
        "competencia = '2027-02-01'", "virada = inicio", "cota_total = -1",
        "cota_total = 'NaN'", "estado = 'INVALIDO'",
    ])
    fun `ciclo rejeita dados invalidos`(mudanca: String) {
        val u = usuario()
        val ciclo = ciclo(u, principal(u))
        rejeita("23514") { jdbc.update("UPDATE ciclo SET $mudanca WHERE id = ?", ciclo) }
    }

    @Test
    fun `competencia deve ser o primeiro dia do mes na criacao`() {
        val u = usuario()
        val c = principal(u)
        rejeita("23514") { ciclo(u, c, "2027-01-02") }
    }

    @ParameterizedTest
    @ValueSource(strings = ["DELETE FROM evento_ciclo", "UPDATE evento_ciclo SET motivo = 'Editar'"])
    fun `eventos gravados sao imutaveis`(comando: String) {
        val u = usuario()
        val ciclo = ciclo(u, principal(u))
        evento(u, ciclo, "PLANEJADO", "ABERTO")
        rejeita("23514") { jdbc.update("$comando WHERE ciclo_id = ?", ciclo) }
    }

    private fun evento(u: Long, ciclo: Long, anterior: String, novo: String, motivo: String = "Teste") =
        jdbc.update(
            "INSERT INTO evento_ciclo (usuario_id, ciclo_id, estado_anterior, estado_novo, motivo) VALUES (?, ?, ?, ?, ?)",
            u, ciclo, anterior, novo, motivo,
        )

    @Test
    fun `evento pertence ao titular do ciclo`() {
        val u = usuario()
        val ciclo = ciclo(u, principal(u))
        val outro = usuario()
        rejeita("23503") { evento(outro, ciclo, "PLANEJADO", "ABERTO") }
    }

    @Test
    fun `nao permite fechar diretamente um planejamento`() {
        val u = usuario()
        val ciclo = ciclo(u, principal(u))
        rejeita("23514") { evento(u, ciclo, "PLANEJADO", "FECHADO") }
    }

    @Test
    fun `transicoes previstas exigem motivo`() {
        val u = usuario()
        val ciclo = ciclo(u, principal(u))
        evento(u, ciclo, "PLANEJADO", "ABERTO")
        evento(u, ciclo, "ABERTO", "FECHADO")
        evento(u, ciclo, "FECHADO", "ABERTO")
        rejeita("23514") { evento(u, ciclo, "ABERTO", "FECHADO", " ") }
    }

    @Test
    fun `cartao de outro usuario nao pode ser associado ao ciclo`() {
        val u = usuario()
        val c = principal(u)
        val ciclo = ciclo(u, c)
        val card = cartao(usuario())
        rejeita("23503") { janela(u, c, ciclo, card, "2026-12-31", "2027-01-31") }
    }

    @Test
    fun `janelas adjacentes atribuem a virada a fevereiro e impedem sobreposicao`() {
        val u = usuario()
        val c = principal(u)
        val card = cartao(u)
        val fev = ciclo(u, c, "2027-02-01")
        janela(u, c, ciclo(u, c), card, "2026-12-31", "2027-01-31")
        janela(u, c, fev, card, "2027-01-31", "2027-02-28")
        assertThat(jdbc.queryForObject(
            "SELECT ciclo_id FROM janela_cartao WHERE cartao_id = ? AND DATE '2027-01-31' >= inicio AND DATE '2027-01-31' < fim_exclusivo",
            Long::class.java, card,
        )).isEqualTo(fev)
        rejeita("23P01") { jdbc.update("UPDATE janela_cartao SET inicio = inicio - 1 WHERE ciclo_id = ?", fev) }
    }

    @Test
    fun `janela vazia nao e valida`() {
        val u = usuario()
        val c = principal(u)
        val ciclo = ciclo(u, c)
        val card = cartao(u)
        rejeita("23514") { janela(u, c, ciclo, card, "2027-01-31", "2027-01-31") }
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    fun `upgrade de V2 para V6 conserva cenarios e pode ser repetido`() {
        fun migrar(versao: String) = Flyway.configure().dataSource(dataSource)
            .schemas("upgrade_calendario").target(versao).load().migrate().migrationsExecuted

        assertThat(migrar("2")).isEqualTo(2)
        val u = id("INSERT INTO upgrade_calendario.usuario (nome) VALUES ('Teste')")
        val c = id("INSERT INTO upgrade_calendario.cenario (usuario_id, nome, tipo) VALUES (?, 'A', 'PRINCIPAL')", u)
        assertThat(migrar("6")).isEqualTo(4)
        assertThat(migrar("6")).isZero()
        assertThat(jdbc.queryForObject(
            "SELECT nome FROM upgrade_calendario.cenario WHERE usuario_id = ? AND id = ?", String::class.java, u, c,
        )).isEqualTo("A")
    }
}

package com.github.thalesmachado.despesas

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.jdbc.Sql
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.sql.SQLException

@SpringBootTest
@Import(PostgresTestConfiguration::class)
@Transactional
@Sql("/fixtures/orcamento.sql")
class ObjetivosMigrationTests @Autowired constructor(private val jdbc: JdbcTemplate) {
    @BeforeEach
    fun preparar() {
        jdbc.update(
            """
            INSERT INTO objetivo (id, usuario_id, nome, valor_alvo, saldo_inicial)
            OVERRIDING SYSTEM VALUE VALUES (-1, -1, 'Viagem', 5000, 1200), (-2, -2, 'Viagem', 5000, 0)
            """.trimIndent(),
        )
        jdbc.update(
            """
            INSERT INTO evento_ciclo (usuario_id, ciclo_id, estado_anterior, estado_novo, motivo)
            SELECT usuario_id, id, 'PLANEJADO', 'ABERTO', 'Teste' FROM ciclo WHERE id IN (-1, -2, -4)
            """.trimIndent(),
        )
    }

    private fun planejar(ciclo: Int = -1, valor: Int = 600, objetivo: Int = -1) = jdbc.queryForObject(
        "INSERT INTO aporte (usuario_id, ciclo_id, objetivo_id, valor) VALUES (-1, ?, ?, ?) RETURNING id",
        Long::class.java, ciclo, objetivo, valor,
    )!!

    private fun confirmar(id: Long, data: String = "2027-01-10") = jdbc.update(
        "UPDATE aporte SET estado = 'CONFIRMADO', confirmado_em = ?::date WHERE id = ?", data, id,
    )

    private fun rejeita(estado: String = "23514", acao: () -> Unit) {
        val erro = assertThrows(DataIntegrityViolationException::class.java) { acao() }
        assertThat((erro.mostSpecificCause as SQLException).sqlState).isEqualTo(estado)
    }

    @ParameterizedTest
    @ValueSource(strings = ["nome = '  '", "valor_alvo = 0", "valor_alvo = 'NaN'", "saldo_inicial = -1", "data_alvo = 'infinity'"])
    fun `rejeita metas invalidas`(campo: String) {
        rejeita { jdbc.update("UPDATE objetivo SET $campo WHERE id = -1") }
    }

    @Test
    fun `meta aceita prazo opcional e inicia zerada`() {
        jdbc.update("INSERT INTO objetivo (usuario_id, nome, valor_alvo) VALUES (-1, 'Casa', 100)")
        assertThat(jdbc.queryForObject(
            "SELECT saldo_inicial = 0 AND data_alvo IS NULL FROM objetivo WHERE nome = 'Casa'", Boolean::class.java,
        )).isTrue()
        jdbc.update("UPDATE objetivo SET data_alvo = '2027-08-15' WHERE id = -1")
        jdbc.update("UPDATE aporte SET previsto_para = '2027-01-15' WHERE id = ?", planejar())
    }

    @Test
    fun `nao vincula objetivo de outro titular`() = rejeita("23503") { planejar(objetivo = -2) }

    @Test
    fun `nao vincula ciclo de outro titular`() = rejeita("23503") { planejar(ciclo = -5) }

    @ParameterizedTest
    @ValueSource(strings = [
        "valor = 0", "valor = -1", "valor = 'NaN'", "estado = 'PAGO'", "estado = 'CONFIRMADO'",
        "confirmado_em = '2027-01-10'", "estado = 'CANCELADO', confirmado_em = '2027-01-10'",
    ])
    fun `rejeita valor ou confirmacao inconsistente`(campo: String) {
        val id = planejar()
        rejeita { jdbc.update("UPDATE aporte SET $campo WHERE id = ?", id) }
    }

    @ParameterizedTest
    @ValueSource(ints = [-3, -4])
    fun `nao confirma em ciclo planejado ou simulacao aberta`(ciclo: Int) {
        val id = planejar(ciclo)
        rejeita { confirmar(id) }
    }

    @Test
    fun `nao aceita reserva em ciclo fechado`() {
        jdbc.update(
            """
            INSERT INTO evento_ciclo (usuario_id, ciclo_id, estado_anterior, estado_novo, motivo)
            SELECT usuario_id, id, 'ABERTO', 'FECHADO', 'Teste' FROM ciclo WHERE id = -1
            """.trimIndent(),
        )
        rejeita { planejar() }
    }

    @Test
    fun `confirmacao repetida e rejeitada`() {
        val id = planejar()
        confirmar(id)
        rejeita { confirmar(id) }
    }

    @Test
    fun `nao apaga historico`() {
        val id = planejar()
        rejeita { jdbc.update("DELETE FROM aporte WHERE id = ?", id) }
    }

    private fun conferir(ciclo: Int, sobra: Int, livre: Int, atual: Int, projetado: Int) {
        val saldos = jdbc.queryForMap(
            """
            SELECT ? - coalesce(sum(a.valor) FILTER (WHERE a.ciclo_id = ?), 0) AS livre,
                   o.saldo_inicial + coalesce(sum(a.valor) FILTER (WHERE a.estado = 'CONFIRMADO'), 0) AS atual,
                   o.saldo_inicial + coalesce(sum(a.valor), 0) AS projetado
            FROM objetivo o
            LEFT JOIN aporte a ON a.objetivo_id = o.id AND a.estado <> 'CANCELADO'
                AND a.ciclo_id IN (
                    SELECT id FROM ciclo WHERE cenario_id = -1
                    AND competencia <= (SELECT competencia FROM ciclo WHERE id = ?)
                )
            WHERE o.id = -1 GROUP BY o.id
            """.trimIndent(), sobra, ciclo, ciclo,
        )
        for ((campo, valor) in mapOf("livre" to livre, "atual" to atual, "projetado" to projetado)) {
            assertThat(saldos[campo] as BigDecimal).describedAs(campo).isEqualByComparingTo(valor.toString())
        }
    }

    @Test
    fun `viagem em dois meses sem dupla contagem nem efeito de simulacao`() {
        planejar(ciclo = -4)
        conferir(-1, 800, 800, 1200, 1200)
        val janeiro = planejar()
        conferir(-1, 800, 200, 1200, 1800)
        confirmar(janeiro)
        conferir(-1, 800, 200, 1800, 1800)
        val fevereiro = planejar(-2, 350)
        conferir(-2, 350, 0, 1800, 2150)
        confirmar(fevereiro, "2027-02-10")
        conferir(-2, 350, 0, 2150, 2150)
    }

    @Test
    fun `cancelamento libera apenas a reserva correspondente`() {
        val id = planejar()
        planejar(valor = 200)
        conferir(-1, 800, 0, 1200, 2000)
        jdbc.update("UPDATE aporte SET estado = 'CANCELADO' WHERE id = ?", id)
        conferir(-1, 800, 600, 1200, 1400)
        rejeita { confirmar(id) }
    }
}

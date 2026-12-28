package com.github.thalesmachado.despesas

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertThrows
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
class OrcamentoMigrationTests @Autowired constructor(private val jdbc: JdbcTemplate) {
    private fun rejeita(estado: String, sql: String) {
        val erro = assertThrows(DataIntegrityViolationException::class.java) { jdbc.update(sql) }
        assertThat((erro.mostSpecificCause as SQLException).sqlState).isEqualTo(estado)
    }

    private val entrada = """
        INSERT INTO entrada (usuario_id, cenario_id, ciclo_id, descricao, valor_previsto, recorrencia_id)
        VALUES (-1, -1, -1, 'Salário', 1000, -1)
    """.trimIndent()

    private fun conta(ciclo: Int = -1) = """
        INSERT INTO despesa (usuario_id, cenario_id, ciclo_id, descricao, categoria_id, valor_previsto, meio, origem, recorrencia_id)
        VALUES (-1, -1, $ciclo, 'Conta', -1, 250, 'PIX', 'BASE', -2)
    """.trimIndent()

    private fun parcela(numero: Int = 1, ciclo: Int = -numero, valor: String = "33.34") = """
        INSERT INTO despesa (usuario_id, cenario_id, ciclo_id, descricao, categoria_id, valor_previsto,
                             meio, origem, cartao_id, parcelamento_id, numero_parcela)
        VALUES (-1, -1, $ciclo, 'Compra', -1, $valor, 'CREDITO', 'PARCELA', -1, -1, $numero)
    """.trimIndent()

    @ParameterizedTest
    @ValueSource(strings = [
        "UPDATE recorrencia SET meio = 'PIX' WHERE id = -1",
        "UPDATE recorrencia SET natureza = 'ENTRADA', meio = NULL, categoria_id = NULL WHERE id = -2",
        "UPDATE recorrencia SET meio = 'CREDITO' WHERE id = -2",
        "UPDATE recorrencia SET dia_vencimento = 32",
        "UPDATE recorrencia SET frequencia = 'DIARIA'",
        "UPDATE recorrencia SET fim = '2026-12-01'",
        "UPDATE parcelamento SET quantidade = 0",
        "UPDATE parcelamento SET valor_total = 0.02",
        "UPDATE parcelamento SET primeira_parcela_incluida = 4",
        "UPDATE provisao SET valor = 'NaN'",
        "UPDATE provisao SET valor = 0",
        "UPDATE provisao SET estado = 'INVALIDO'",
    ])
    fun `rejeita regras financeiras inconsistentes`(sql: String) = rejeita("23514", sql)

    @ParameterizedTest
    @ValueSource(strings = [
        "UPDATE recorrencia SET categoria_id = -2 WHERE id = -2",
        "UPDATE parcelamento SET primeiro_ciclo_id = -4",
        "UPDATE provisao SET ciclo_id = -5",
    ])
    fun `cadastros respeitam conta e cenario`(sql: String) = rejeita("23503", sql)

    @Test
    fun `recorrencia cancelada nao e regenerada no mesmo ciclo`() {
        jdbc.update(entrada)
        jdbc.update("UPDATE entrada SET estado = 'CANCELADO'")
        rejeita("23505", entrada)
    }

    @Test
    fun `despesa recorrente pode se repetir somente em outro ciclo`() {
        jdbc.update(conta())
        jdbc.update(conta(-2))
        rejeita("23505", conta())
    }

    @Test
    fun `realizacao preserva a previsao sem somar os dois valores`() {
        jdbc.update("INSERT INTO evento_ciclo (usuario_id, ciclo_id, estado_anterior, estado_novo, motivo) VALUES (-1,-1,'PLANEJADO','ABERTO','Teste')")
        jdbc.update(conta())
        jdbc.update("UPDATE despesa SET estado = 'REALIZADO', valor_realizado = 310, data_realizacao = '2027-01-10'")
        assertThat(jdbc.queryForObject(
            "SELECT coalesce(valor_realizado, valor_previsto) - valor_previsto FROM despesa",
            BigDecimal::class.java,
        )).isEqualByComparingTo("60")
    }

    @ParameterizedTest
    @ValueSource(strings = ["estado = 'REALIZADO'", "valor_realizado = 100", "valor_previsto = NULL", "valor_previsto = -1"])
    fun `previsao e realizacao exigem campos coerentes`(mudanca: String) {
        jdbc.update(entrada)
        rejeita("23514", "UPDATE entrada SET $mudanca")
    }

    @ParameterizedTest
    @ValueSource(strings = ["categoria_id = -2", "ciclo_id = -4", "ciclo_id = -2, provisao_id = -1"])
    fun `despesa valida categoria natureza cenario e ciclo da provisao`(mudanca: String) {
        jdbc.update(conta())
        rejeita("23503", "UPDATE despesa SET $mudanca")
    }

    @ParameterizedTest
    @ValueSource(strings = [
        "semanal = true, provisao_id = -1, data_compra = '2027-01-02'",
        "semanal = true", "origem = 'NOVA', recorrencia_id = NULL",
        "cartao_id = -1", "meio = 'CREDITO'", "numero_parcela = 1",
        "estado = 'REALIZADO', valor_realizado = 310",
    ])
    fun `despesa valida origem cartao e consumo de reservas`(mudanca: String) {
        jdbc.update(conta())
        rejeita("23514", "UPDATE despesa SET $mudanca")
    }

    @Test
    fun `parcela nao pode usar outro cartao mesmo com janela valida`() {
        jdbc.update(parcela())
        rejeita("23503", "UPDATE despesa SET cartao_id = -2")
    }

    @Test
    fun `parcela realizada nao pode ter seu valor reescrito`() {
        jdbc.update("INSERT INTO evento_ciclo (usuario_id, ciclo_id, estado_anterior, estado_novo, motivo) VALUES (-1,-1,'PLANEJADO','ABERTO','Teste')")
        jdbc.update(parcela())
        jdbc.update("UPDATE despesa SET estado = 'REALIZADO', valor_realizado = 33.34, data_realizacao = current_date")
        rejeita("23514", "UPDATE despesa SET valor_realizado = 999")
    }

    @Test
    fun `uma parcela por ciclo`() {
        jdbc.update(parcela())
        rejeita("23505", parcela(numero = 2, ciclo = -1))
    }

    @ParameterizedTest
    @ValueSource(strings = [
        "UPDATE despesa SET numero_parcela = 99 WHERE numero_parcela = 1",
        "UPDATE despesa SET valor_previsto = 33.32 WHERE numero_parcela = 2",
        "UPDATE parcelamento SET primeira_competencia = '2027-02-01'",
        "DELETE FROM despesa WHERE numero_parcela = 3",
    ])
    fun `valida cronograma completo ao concluir transacao`(mudanca: String) {
        jdbc.update(parcela())
        jdbc.update(parcela(2, valor = "33.33"))
        jdbc.update(parcela(3, valor = "33.33"))
        jdbc.update(mudanca)
        rejeita("23514", "SET CONSTRAINTS ALL IMMEDIATE")
    }

    @Test
    fun `parcelas somam o total e nao repetem numero`() {
        jdbc.update(parcela())
        for (numero in 2..3) {
            jdbc.update(parcela(numero, valor = "33.33"))
        }
        jdbc.execute("SET CONSTRAINTS ALL IMMEDIATE")
        assertThat(jdbc.queryForObject(
            "SELECT sum(valor_previsto) FROM despesa WHERE parcelamento_id = -1", BigDecimal::class.java,
        )).isEqualByComparingTo("100")
        rejeita("23505", "UPDATE despesa SET numero_parcela = 1 WHERE ciclo_id = -2")
    }

    @Test
    fun `compra imprevista pode ser realizada sem previsao`() {
        jdbc.update("INSERT INTO evento_ciclo (usuario_id, ciclo_id, estado_anterior, estado_novo, motivo) VALUES (-1,-1,'PLANEJADO','ABERTO','Teste')")
        jdbc.update(
            """
            INSERT INTO despesa (usuario_id, cenario_id, ciclo_id, descricao, categoria_id,
                valor_realizado, data_compra, data_realizacao, estado, meio, origem)
            VALUES (-1, -1, -1, 'Extra', -1, 10, '2027-01-05', '2027-01-05', 'REALIZADO', 'PIX', 'NOVA')
            """.trimIndent(),
        )
        assertThat(jdbc.queryForObject("SELECT valor_previsto IS NULL FROM despesa", Boolean::class.java)).isTrue()
    }

    @Test
    fun `recorrencia de entrada nao pode virar despesa`() {
        jdbc.update(conta())
        rejeita("23503", "UPDATE despesa SET recorrencia_id = -1")
    }

    @Test
    fun `entrada nao usa recorrencia do principal em simulacao`() {
        jdbc.update(entrada)
        rejeita("23503", "UPDATE entrada SET cenario_id = -3, ciclo_id = -4")
    }

    private val transferencia = "INSERT INTO transferencia (usuario_id, cenario_id, origem_id, destino_id, valor)"

    @ParameterizedTest
    @ValueSource(ints = [-4, -5])
    fun `transferencia nao cruza cenarios ou titulares`(destino: Int) =
        rejeita("23503", "$transferencia VALUES (-1, -1, -1, $destino, 200)")

    @Test
    fun `transferencia precisa de ciclos distintos`() =
        rejeita("23514", "$transferencia VALUES (-1, -1, -1, -1, 200)")

    @Test
    fun `transferencia debita e credita o mesmo valor`() {
        jdbc.update("$transferencia VALUES (-1, -1, -1, -2, 200)")
        assertThat(jdbc.queryForList(
            """
            SELECT CASE WHEN c.id = t.origem_id THEN -t.valor ELSE t.valor END
            FROM transferencia t JOIN ciclo c ON c.id IN (t.origem_id, t.destino_id)
            ORDER BY c.competencia
            """.trimIndent(), BigDecimal::class.java,
        )).containsExactly(BigDecimal("-200.00"), BigDecimal("200.00"))
    }
}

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
import java.sql.SQLException

@SpringBootTest
@Import(PostgresTestConfiguration::class)
@Transactional
@Sql("/fixtures/orcamento.sql")
class ConsistenciaMigrationTests @Autowired constructor(private val jdbc: JdbcTemplate) {
    private fun rejeita(sql: String) {
        val erro = assertThrows(DataIntegrityViolationException::class.java) { jdbc.update(sql) }
        assertThat((erro.mostSpecificCause as SQLException).sqlState).isEqualTo("23514")
    }

    private fun transicao(anterior: String, novo: String, ciclo: Int = -1) = """
        INSERT INTO evento_ciclo (usuario_id, ciclo_id, estado_anterior, estado_novo, motivo)
        VALUES (-1, $ciclo, '$anterior', '$novo', 'Conferência')
    """.trimIndent()

    private fun abrir() = jdbc.update(transicao("PLANEJADO", "ABERTO"))

    private fun reservar() {
        jdbc.update("INSERT INTO objetivo (usuario_id, nome, valor_alvo) VALUES (-1, 'Viagem', 500)")
        jdbc.update("INSERT INTO aporte (usuario_id, objetivo_id, ciclo_id, valor) SELECT -1, id, -1, 100 FROM objetivo WHERE usuario_id = -1")
    }

    @Test
    fun `estado so muda via evento e exige estado anterior correto`() {
        abrir()
        jdbc.update(transicao("ABERTO", "FECHADO"))
        jdbc.update(transicao("FECHADO", "ABERTO"))
        assertThat(jdbc.queryForObject("SELECT estado FROM ciclo WHERE id = -1", String::class.java)).isEqualTo("ABERTO")
        assertThat(jdbc.queryForObject("SELECT version FROM ciclo WHERE id = -1", Long::class.java)).isEqualTo(3L)
        rejeita(transicao("PLANEJADO", "ABERTO"))
    }

    @Test
    fun `bloqueia fechamento com reserva pendente`() {
        abrir()
        reservar()
        rejeita(transicao("ABERTO", "FECHADO"))
    }

    @ParameterizedTest
    @ValueSource(strings = [
        "UPDATE aporte SET valor = 450, estado = 'CONFIRMADO', confirmado_em = current_date",
        "UPDATE aporte SET previsto_para = current_date, estado = 'CANCELADO'",
    ])
    fun `transicao preserva os termos da reserva`(sql: String) {
        abrir()
        reservar()
        jdbc.update("UPDATE aporte SET valor = 110")
        rejeita(sql)
    }

    @ParameterizedTest
    @ValueSource(strings = [
        "UPDATE ciclo SET cota_total = 10 WHERE id = -1",
        "UPDATE provisao SET ciclo_id = -2 WHERE id = -1",
        "DELETE FROM provisao WHERE id = -1",
        "UPDATE janela_cartao SET inicio = inicio + 1 WHERE ciclo_id = -1",
        "INSERT INTO entrada (usuario_id,cenario_id,ciclo_id,descricao,valor_previsto) VALUES (-1,-1,-1,'Extra',10)",
        "INSERT INTO transferencia (usuario_id,cenario_id,origem_id,destino_id,valor) VALUES (-1,-1,-1,-2,10)",
    ])
    fun `preserva mes fechado inclusive vinculos antigos`(sql: String) {
        abrir()
        jdbc.update(transicao("ABERTO", "FECHADO"))
        rejeita(sql)
    }

    @ParameterizedTest
    @ValueSource(strings = [
        "UPDATE ciclo SET estado = 'ABERTO' WHERE id = -1",
        "UPDATE usuario SET public_id = gen_random_uuid() WHERE id = -1",
        "UPDATE cenario SET base_inicial = '{\"versao\":2}' WHERE id = -3",
        "INSERT INTO transferencia (usuario_id,cenario_id,origem_id,destino_id,valor) VALUES (-1,-1,-2,-1,10)",
        "INSERT INTO cenario (usuario_id,nome,tipo,origem_id,competencia_inicial,competencia_final,copiado_em,base_inicial) SELECT usuario_id,'Cópia',tipo,id,competencia_inicial,competencia_final,now(),base_inicial FROM cenario WHERE id = -3",
    ])
    fun `rejeita alteracoes incompatíveis com o contrato`(sql: String) = rejeita(sql)

    @Test
    fun `simulacao aberta nao realiza receitas`() {
        jdbc.update(transicao("PLANEJADO", "ABERTO", -4))
        rejeita("""
            INSERT INTO entrada (usuario_id,cenario_id,ciclo_id,descricao,estado,valor_realizado,data_realizacao)
            VALUES (-1,-3,-4,'Extra','REALIZADO',10,current_date)
        """.trimIndent())
    }

    @Test
    fun `simulacao parcial conserva o numero e os centavos da parcela original`() {
        jdbc.update("DELETE FROM parcelamento WHERE id = -1")
        jdbc.update(
            """
            INSERT INTO cenario (id, usuario_id, nome, tipo, origem_id, competencia_inicial,
                competencia_final, copiado_em, base_inicial) OVERRIDING SYSTEM VALUE
            VALUES (-6,-1,'Fevereiro','SIMULACAO',-1,'2027-02-01','2027-02-01',now(),'{"versao":1}')
            """.trimIndent(),
        )
        jdbc.update(
            """
            INSERT INTO ciclo (id, usuario_id, cenario_id, competencia, inicio, virada) OVERRIDING SYSTEM VALUE
            VALUES (-6,-1,-6,'2027-02-01','2027-01-28','2027-02-28')
            """.trimIndent(),
        )
        jdbc.update(
            """
            INSERT INTO janela_cartao (ciclo_id, cartao_id, usuario_id, cenario_id, inicio, fim_exclusivo)
            VALUES (-6, -1, -1, -6, '2027-01-28', '2027-02-28')
            """.trimIndent(),
        )
        jdbc.update(
            """
            INSERT INTO parcelamento (usuario_id, cenario_id, cartao_id, primeiro_ciclo_id, descricao,
                quantidade, valor_total, primeira_competencia, primeira_parcela_incluida)
            VALUES (-1, -6, -1, -6, 'Compra', 3, 100, '2026-12-01', 3)
            """.trimIndent(),
        )
        jdbc.update(
            """
            INSERT INTO despesa (usuario_id, cenario_id, ciclo_id, descricao, categoria_id, valor_previsto,
                meio, origem, cartao_id, parcelamento_id, numero_parcela)
            SELECT -1, -6, -6, 'Compra', -1, 33.33, 'CREDITO', 'PARCELA', -1, id, 3 FROM parcelamento
            """.trimIndent(),
        )
        jdbc.execute("SET CONSTRAINTS ALL IMMEDIATE")
    }

    @Test
    fun `confirmacao nao pode pular o planejamento`() {
        abrir()
        reservar()
        rejeita("""
            INSERT INTO aporte (usuario_id, objetivo_id, ciclo_id, valor, estado, confirmado_em)
            SELECT usuario_id, objetivo_id, ciclo_id, valor, 'CONFIRMADO', current_date FROM aporte
        """.trimIndent())
    }

    @Test
    fun `fechamento preserva a ponta de destino de uma transferencia`() {
        jdbc.update("INSERT INTO transferencia (usuario_id,cenario_id,origem_id,destino_id,valor) VALUES (-1,-1,-1,-2,10)")
        jdbc.update(transicao("PLANEJADO", "ABERTO", -2))
        jdbc.update(transicao("ABERTO", "FECHADO", -2))
        rejeita("UPDATE transferencia SET destino_id = -3")
    }
}

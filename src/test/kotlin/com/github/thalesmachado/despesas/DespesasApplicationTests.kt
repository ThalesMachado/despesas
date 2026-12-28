package com.github.thalesmachado.despesas

import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest

@SpringBootTest(
    properties = [
        "spring.datasource.url=jdbc:h2:mem:despesas",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
    ],
)
class DespesasApplicationTests {
    @Test
    fun contextLoads() {
    }
}

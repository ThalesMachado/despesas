package com.github.thalesmachado.despesas

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class DespesasApplication

fun main(args: Array<String>) {
    runApplication<DespesasApplication>(*args)
}

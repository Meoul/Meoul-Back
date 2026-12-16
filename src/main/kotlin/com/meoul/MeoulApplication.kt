package com.meoul

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class MeoulApplication

fun main(args: Array<String>) {
    runApplication<MeoulApplication>(*args)
}

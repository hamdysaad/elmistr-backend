package com.elmistr.backend

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class ElmistrBackendApplication

fun main(args: Array<String>) {
	runApplication<ElmistrBackendApplication>(*args)
}

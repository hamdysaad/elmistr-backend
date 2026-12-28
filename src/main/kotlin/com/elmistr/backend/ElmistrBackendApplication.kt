package com.elmistr.backend

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.runApplication

@SpringBootApplication
@ConfigurationPropertiesScan
class ElmistrBackendApplication

fun main(args: Array<String>) {
	runApplication<ElmistrBackendApplication>(*args)
}

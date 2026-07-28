package io.github.jwyoon1220.streamit.web

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class StreamItWebApplication

fun main(args: Array<String>) {
    runApplication<StreamItWebApplication>(*args)
}

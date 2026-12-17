package thor.bridgeminimax.worker

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class MinimaxApplication

fun main(args: Array<String>) {
    runApplication<MinimaxApplication>(*args)
}

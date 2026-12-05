package thor.bridgeminimax.worker

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
public class MinimaxApplication

public fun main(args: Array<String>) {
    runApplication<MinimaxApplication>(*args)
}

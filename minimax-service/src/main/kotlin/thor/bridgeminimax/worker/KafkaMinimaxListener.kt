package thor.bridgeminimax.worker

import kotlinx.coroutines.runBlocking
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.stereotype.Component
import thor.bridgeminimax.contracts.CalculationFinished
import thor.bridgeminimax.contracts.CalculationRequested
import thor.bridgeminimax.contracts.MinimaxTopics
import tools.jackson.databind.ObjectMapper

@Component
public class KafkaMinimaxListener(
    private val calculator: MinimaxCalculator,
    private val messages: CalculationMessages,
    private val json: ObjectMapper,
) {
    @KafkaListener(topics = [MinimaxTopics.REQUESTS], groupId = "minimax-worker")
    public fun calculate(payload: String) {
        val request: CalculationRequested = json.readValue(payload, CalculationRequested::class.java)
        if (messages.alreadyProcessed(request.revision)) return

        val result: CalculationFinished =
            try {
                val table = runBlocking { calculator.calculate(request.deal) }
                CalculationFinished(request.boardId, request.revision, table, null)
            } catch (error: CalculationFailed) {
                CalculationFinished(request.boardId, request.revision, null, error.error)
            }
        messages.finish(result)
    }
}

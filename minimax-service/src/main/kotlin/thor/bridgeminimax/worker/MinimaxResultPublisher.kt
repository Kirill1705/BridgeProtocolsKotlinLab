package thor.bridgeminimax.worker

import kotlinx.coroutines.future.await
import kotlinx.coroutines.runBlocking
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import thor.bridgeminimax.contracts.MinimaxTopics

@Component
public class MinimaxResultPublisher(
    private val messages: CalculationMessages,
    private val kafka: KafkaTemplate<String, String>,
) {
    @Scheduled(fixedDelayString = "\${minimax.outbox-delay-ms:250}")
    public fun publishPending() {
        val result: PendingResult = messages.nextUnpublished() ?: return
        runBlocking {
            kafka.send(MinimaxTopics.RESULTS, result.boardId.toString(), result.payload).await()
        }
        messages.markPublished(result.revision)
    }
}

package thor.bridge_tournament.infrastructure.minimax

import kotlinx.coroutines.future.await
import kotlinx.coroutines.runBlocking
import org.apache.kafka.clients.admin.NewTopic
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.kafka.config.TopicBuilder
import org.springframework.kafka.core.KafkaAdmin
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.kafka.listener.DefaultErrorHandler
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.util.backoff.FixedBackOff
import thor.bridge_tournament.core.minimax.SavedDealRepository
import thor.bridgeminimax.contracts.CalculationFinished
import thor.bridgeminimax.contracts.CalculationRequested
import thor.bridgeminimax.contracts.MinimaxTopics
import tools.jackson.core.JacksonException
import tools.jackson.databind.ObjectMapper

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = ["bridge.minimax.messaging-enabled"], havingValue = "true", matchIfMissing = true)
public class KafkaMinimaxConfig {
    @Bean
    public fun minimaxTopics(): KafkaAdmin.NewTopics = KafkaAdmin.NewTopics(topic(MinimaxTopics.REQUESTS), topic(MinimaxTopics.RESULTS))

    @Bean
    public fun kafkaErrorHandler(): DefaultErrorHandler =
        DefaultErrorHandler(FixedBackOff(1000, FixedBackOff.UNLIMITED_ATTEMPTS)).apply {
            addNotRetryableExceptions(JacksonException::class.java, IllegalArgumentException::class.java)
        }

    private fun topic(name: String): NewTopic =
        TopicBuilder
            .name(name)
            .partitions(1)
            .replicas(1)
            .build()
}

@Component
@ConditionalOnProperty(name = ["bridge.minimax.messaging-enabled"], havingValue = "true", matchIfMissing = true)
public class KafkaMinimaxExchange(
    private val deals: SavedDealRepository,
    private val kafka: KafkaTemplate<String, String>,
    private val json: ObjectMapper,
) {
    @Scheduled(fixedDelayString = "\${bridge.minimax.outbox-delay-ms:250}")
    public fun publishPending() {
        val request: CalculationRequested = deals.nextUnpublished() ?: return
        runBlocking {
            kafka.send(MinimaxTopics.REQUESTS, request.boardId.toString(), json.writeValueAsString(request)).await()
        }
        deals.markPublished(request)
    }

    @KafkaListener(topics = [MinimaxTopics.RESULTS], groupId = "board-minimax-results")
    public fun saveResult(payload: String) {
        deals.saveResult(json.readValue(payload, CalculationFinished::class.java))
    }
}

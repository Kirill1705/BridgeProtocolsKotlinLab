package thor.bridgeminimax.worker

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.kafka.config.ContainerCustomizer
import org.springframework.kafka.listener.ConcurrentMessageListenerContainer
import org.springframework.kafka.listener.DefaultErrorHandler
import org.springframework.scheduling.annotation.EnableScheduling
import org.springframework.util.backoff.FixedBackOff
import tools.jackson.core.JacksonException

@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class KafkaConfig {
    @Bean
    public fun listenerShutdown(): ContainerCustomizer<Any, Any, ConcurrentMessageListenerContainer<Any, Any>> =
        ContainerCustomizer { it.containerProperties.shutdownTimeout = 20_000 }

    @Bean
    public fun kafkaErrorHandler(): DefaultErrorHandler =
        DefaultErrorHandler(FixedBackOff(1000, FixedBackOff.UNLIMITED_ATTEMPTS)).apply {
            addNotRetryableExceptions(JacksonException::class.java, IllegalArgumentException::class.java)
        }
}

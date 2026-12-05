package thor.bridge_tournament.infrastructure

import org.springframework.stereotype.Component
import org.springframework.transaction.support.TransactionTemplate
import thor.bridge_tournament.core.port.output.TransactionalManager
import java.util.function.Supplier

@Component
class TransactionalManagerImpl(
    private val transactionTemplate: TransactionTemplate,
) : TransactionalManager {
    override fun <T : Any> executeTransactional(action: Supplier<T>): T = requireNotNull(transactionTemplate.execute { action.get() })

    override fun executeTransactional(action: Runnable) {
        transactionTemplate.executeWithoutResult { action.run() }
    }
}

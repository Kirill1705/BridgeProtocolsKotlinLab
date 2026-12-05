package thor.bridgeminimax.worker

import kotlinx.coroutines.future.await
import kotlinx.coroutines.withTimeoutOrNull
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import thor.bridgeminimax.contracts.CalculationError
import thor.bridgeminimax.contracts.Deal
import thor.bridgeminimax.contracts.MinimaxTable
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.CompletableFuture
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

public class CalculationFailed(
    public val error: CalculationError,
    message: String,
) : RuntimeException(message)

@Service
public class MinimaxCalculator(
    private val solver: DdsSolver,
    @Value("\${minimax.calculation-timeout-ms:10000}") private val timeoutMs: Long,
) : AutoCloseable {
    private val executor: ThreadPoolExecutor =
        ThreadPoolExecutor(
            1,
            1,
            0,
            TimeUnit.SECONDS,
            ArrayBlockingQueue(8),
            Thread
                .ofPlatform()
                .daemon()
                .name("dds-worker")
                .factory(),
        )

    public suspend fun calculate(deal: Deal): MinimaxTable {
        val validated: Deal =
            try {
                deal.validated()
            } catch (error: IllegalArgumentException) {
                throw CalculationFailed(CalculationError.INVALID_DEAL, error.message ?: "Invalid deal")
            }

        return withTimeoutOrNull(timeoutMs) { runSolver(validated) }
            ?: throw CalculationFailed(CalculationError.TIMEOUT, "DDS calculation timed out")
    }

    private suspend fun runSolver(deal: Deal): MinimaxTable {
        val result = CompletableFuture<MinimaxTable>()
        val task =
            Runnable {
                if (!result.isCancelled) {
                    try {
                        result.complete(solver.calculate(deal))
                    } catch (error: RuntimeException) {
                        solverFailed(result, error)
                    } catch (error: LinkageError) {
                        solverFailed(result, error)
                    }
                }
            }
        try {
            executor.execute(task)
        } catch (_: RejectedExecutionException) {
            throw CalculationFailed(CalculationError.OVERLOADED, "DDS queue is full or shutting down")
        }

        try {
            return result.await()
        } finally {
            if (result.isCancelled) executor.remove(task)
        }
    }

    private fun solverFailed(
        result: CompletableFuture<MinimaxTable>,
        error: Throwable,
    ) {
        log.error("DDS calculation failed", error)
        result.completeExceptionally(CalculationFailed(CalculationError.DDS_UNAVAILABLE, "DDS calculation failed"))
    }

    public override fun close() {
        executor.shutdown()
        try {
            if (!executor.awaitTermination(timeoutMs, TimeUnit.MILLISECONDS)) executor.shutdownNow()
        } catch (_: InterruptedException) {
            executor.shutdownNow()
            Thread.currentThread().interrupt()
        }
    }

    private companion object {
        private val log: Logger = LoggerFactory.getLogger(MinimaxCalculator::class.java)
    }
}

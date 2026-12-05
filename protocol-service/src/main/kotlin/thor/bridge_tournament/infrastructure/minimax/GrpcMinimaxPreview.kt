package thor.bridge_tournament.infrastructure.minimax

import io.grpc.Status
import io.grpc.StatusException
import kotlinx.coroutines.delay
import org.springframework.beans.factory.annotation.Value
import org.springframework.grpc.client.GrpcChannelFactory
import org.springframework.stereotype.Component
import thor.bridge_tournament.core.minimax.MinimaxPreview
import thor.bridge_tournament.core.minimax.MinimaxPreviewFailed
import thor.bridge_tournament.core.minimax.PreviewFailure
import thor.bridgeminimax.contracts.Deal
import thor.bridgeminimax.contracts.MinimaxTable
import thor.bridgeminimax.contracts.toGrpc
import thor.bridgeminimax.contracts.toTable
import thor.bridgeminimax.grpc.MinimaxRequest
import thor.bridgeminimax.grpc.MinimaxResponse
import thor.bridgeminimax.grpc.MinimaxServiceGrpcKt.MinimaxServiceCoroutineStub
import java.util.concurrent.TimeUnit

@Component
public class GrpcMinimaxPreview(
    channels: GrpcChannelFactory,
    @Value("\${bridge.minimax.preview-timeout-ms:12000}") private val timeoutMs: Long,
) : MinimaxPreview {
    private val stub: MinimaxServiceCoroutineStub = MinimaxServiceCoroutineStub(channels.createChannel("minimax"))

    public override suspend fun calculate(deal: Deal): MinimaxTable {
        val request: MinimaxRequest = deal.toGrpc()
        val call: MinimaxServiceCoroutineStub = stub.withDeadlineAfter(timeoutMs, TimeUnit.MILLISECONDS)
        val response: MinimaxResponse =
            try {
                calculateWithRetry(call, request)
            } catch (error: StatusException) {
                val reason: PreviewFailure =
                    when (error.status.code) {
                        Status.Code.DEADLINE_EXCEEDED -> PreviewFailure.TIMEOUT
                        Status.Code.UNAVAILABLE, Status.Code.RESOURCE_EXHAUSTED -> PreviewFailure.UNAVAILABLE
                        else -> PreviewFailure.INVALID_RESPONSE
                    }
                throw MinimaxPreviewFailed(reason, error)
            }
        try {
            return response.toTable()
        } catch (error: IllegalArgumentException) {
            throw MinimaxPreviewFailed(PreviewFailure.INVALID_RESPONSE, error)
        }
    }

    private suspend fun calculateWithRetry(
        call: MinimaxServiceCoroutineStub,
        request: MinimaxRequest,
    ): MinimaxResponse =
        try {
            call.calculateMinimax(request)
        } catch (error: StatusException) {
            if (error.status.code != Status.Code.UNAVAILABLE) throw error
            delay(150)
            call.calculateMinimax(request)
        }
}

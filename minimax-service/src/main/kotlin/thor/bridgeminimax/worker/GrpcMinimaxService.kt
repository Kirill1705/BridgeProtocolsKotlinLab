package thor.bridgeminimax.worker

import io.grpc.Status
import org.springframework.stereotype.Service
import thor.bridgeminimax.contracts.CalculationError
import thor.bridgeminimax.contracts.toDeal
import thor.bridgeminimax.contracts.toGrpc
import thor.bridgeminimax.grpc.MinimaxRequest
import thor.bridgeminimax.grpc.MinimaxResponse
import thor.bridgeminimax.grpc.MinimaxServiceGrpcKt

@Service
public class GrpcMinimaxService(
    private val calculator: MinimaxCalculator,
) : MinimaxServiceGrpcKt.MinimaxServiceCoroutineImplBase() {
    public override suspend fun calculateMinimax(request: MinimaxRequest): MinimaxResponse =
        try {
            calculator.calculate(request.toDeal()).toGrpc()
        } catch (error: CalculationFailed) {
            val status: Status =
                when (error.error) {
                    CalculationError.INVALID_DEAL -> Status.INVALID_ARGUMENT
                    CalculationError.TIMEOUT -> Status.DEADLINE_EXCEEDED
                    CalculationError.OVERLOADED -> Status.RESOURCE_EXHAUSTED
                    CalculationError.DDS_UNAVAILABLE -> Status.INTERNAL
                }
            throw status.withDescription(error.message).asException()
        }
}

package thor.bridgeminimax.contracts

import java.util.UUID

object MinimaxTopics {
    const val REQUESTS: String = "minimax.requests.v1"
    const val RESULTS: String = "minimax.results.v1"
}

data class CalculationRequested(
    val boardId: Int,
    val revision: UUID,
    val deal: Deal,
)

data class CalculationFinished(
    val boardId: Int,
    val revision: UUID,
    val table: MinimaxTable?,
    val error: CalculationError?,
) {
    init {
        require((table == null) != (error == null)) { "A calculation must have either a result or an error" }
    }
}

enum class CalculationError {
    INVALID_DEAL,
    TIMEOUT,
    OVERLOADED,
    DDS_UNAVAILABLE,
}

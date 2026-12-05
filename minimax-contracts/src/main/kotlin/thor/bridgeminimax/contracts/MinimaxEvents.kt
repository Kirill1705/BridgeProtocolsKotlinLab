package thor.bridgeminimax.contracts

import java.util.UUID

public object MinimaxTopics {
    public const val REQUESTS: String = "minimax.requests.v1"
    public const val RESULTS: String = "minimax.results.v1"
}

public data class CalculationRequested(
    public val boardId: Int,
    public val revision: UUID,
    public val deal: Deal,
)

public data class CalculationFinished(
    public val boardId: Int,
    public val revision: UUID,
    public val table: MinimaxTable?,
    public val error: CalculationError?,
) {
    init {
        require((table == null) != (error == null)) { "A calculation must have either a result or an error" }
    }
}

public enum class CalculationError {
    INVALID_DEAL,
    TIMEOUT,
    OVERLOADED,
    DDS_UNAVAILABLE,
}

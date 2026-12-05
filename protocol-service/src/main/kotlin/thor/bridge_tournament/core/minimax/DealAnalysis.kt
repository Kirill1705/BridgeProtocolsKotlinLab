package thor.bridge_tournament.core.minimax

import thor.bridgeminimax.contracts.CalculationError
import thor.bridgeminimax.contracts.MinimaxTable
import java.util.UUID

public data class DealAnalysis(
    public val boardId: Int,
    public val revision: UUID,
    public val status: AnalysisStatus,
    public val table: MinimaxTable? = null,
    public val error: CalculationError? = null,
)

public enum class AnalysisStatus {
    PENDING,
    READY,
    FAILED,
}

public class SavedDealNotFound(
    boardId: Int,
) : RuntimeException("No saved deal for board $boardId")

public enum class PreviewFailure {
    TIMEOUT,
    UNAVAILABLE,
    INVALID_RESPONSE,
}

public class MinimaxPreviewFailed(
    public val reason: PreviewFailure,
    cause: Throwable,
) : RuntimeException(cause)

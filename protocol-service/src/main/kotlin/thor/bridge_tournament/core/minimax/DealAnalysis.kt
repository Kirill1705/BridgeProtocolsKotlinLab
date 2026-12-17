package thor.bridge_tournament.core.minimax

import thor.bridgeminimax.contracts.CalculationError
import thor.bridgeminimax.contracts.MinimaxTable
import java.util.UUID

data class DealAnalysis(
    val boardId: Int,
    val revision: UUID,
    val status: AnalysisStatus,
    val table: MinimaxTable? = null,
    val error: CalculationError? = null,
)

enum class AnalysisStatus {
    PENDING,
    READY,
    FAILED,
}

class SavedDealNotFound(
    boardId: Int,
) : RuntimeException("No saved deal for board $boardId")

enum class PreviewFailure {
    TIMEOUT,
    UNAVAILABLE,
    INVALID_RESPONSE,
}

class MinimaxPreviewFailed(
    val reason: PreviewFailure,
    cause: Throwable,
) : RuntimeException(cause)

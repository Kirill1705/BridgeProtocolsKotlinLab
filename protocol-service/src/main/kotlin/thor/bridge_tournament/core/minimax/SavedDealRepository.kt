package thor.bridge_tournament.core.minimax

import thor.bridgeminimax.contracts.CalculationFinished
import thor.bridgeminimax.contracts.CalculationRequested

interface SavedDealRepository {
    fun save(request: CalculationRequested)

    fun find(boardId: Int): DealAnalysis?

    fun nextUnpublished(): CalculationRequested?

    fun markPublished(request: CalculationRequested)

    fun saveResult(result: CalculationFinished)
}

package thor.bridge_tournament.core.minimax

import thor.bridgeminimax.contracts.CalculationFinished
import thor.bridgeminimax.contracts.CalculationRequested

public interface SavedDealRepository {
    public fun save(request: CalculationRequested)

    public fun find(boardId: Int): DealAnalysis?

    public fun nextUnpublished(): CalculationRequested?

    public fun markPublished(request: CalculationRequested)

    public fun saveResult(result: CalculationFinished)
}

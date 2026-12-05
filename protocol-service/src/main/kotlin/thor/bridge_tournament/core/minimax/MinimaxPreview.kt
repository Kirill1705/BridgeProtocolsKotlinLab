package thor.bridge_tournament.core.minimax

import thor.bridgeminimax.contracts.Deal
import thor.bridgeminimax.contracts.MinimaxTable

public interface MinimaxPreview {
    public suspend fun calculate(deal: Deal): MinimaxTable
}

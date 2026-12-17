package thor.bridge_tournament.core.minimax

import thor.bridgeminimax.contracts.Deal
import thor.bridgeminimax.contracts.MinimaxTable

interface MinimaxPreview {
    suspend fun calculate(deal: Deal): MinimaxTable
}

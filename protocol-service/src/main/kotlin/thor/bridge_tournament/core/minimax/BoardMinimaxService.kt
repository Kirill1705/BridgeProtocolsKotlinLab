package thor.bridge_tournament.core.minimax

import org.springframework.stereotype.Service
import thor.bridge_tournament.core.port.input.BoardService
import thor.bridgeminimax.contracts.CalculationRequested
import thor.bridgeminimax.contracts.Deal
import thor.bridgeminimax.contracts.MinimaxTable
import java.util.UUID

@Service
public class BoardMinimaxService(
    private val boards: BoardService,
    private val deals: SavedDealRepository,
    private val preview: MinimaxPreview,
) {
    public fun save(
        boardId: Int,
        deal: Deal,
    ): DealAnalysis {
        val validated: Deal = deal.validated()
        boards.getById(boardId)
        val revision: UUID = UUID.randomUUID()
        deals.save(CalculationRequested(boardId, revision, validated))
        return DealAnalysis(boardId, revision, AnalysisStatus.PENDING)
    }

    public fun getAnalysis(boardId: Int): DealAnalysis = deals.find(boardId) ?: throw SavedDealNotFound(boardId)

    public suspend fun preview(deal: Deal): MinimaxTable = preview.calculate(deal.validated())
}

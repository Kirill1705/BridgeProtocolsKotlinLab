package thor.bridge_tournament.presentation.rest

import jakarta.validation.constraints.Positive
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import thor.bridge_tournament.core.minimax.BoardMinimaxService
import thor.bridge_tournament.core.minimax.DealAnalysis
import thor.bridgeminimax.contracts.Deal
import thor.bridgeminimax.contracts.MinimaxTable

@RestController
public class MinimaxController(
    private val minimax: BoardMinimaxService,
) {
    @PostMapping("/boards/{boardId}/deal")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public fun saveDeal(
        @PathVariable @Positive boardId: Int,
        @RequestBody deal: Deal,
    ): DealAnalysis = minimax.save(boardId, deal)

    @GetMapping("/boards/{boardId}/minimax")
    public fun getAnalysis(
        @PathVariable @Positive boardId: Int,
    ): DealAnalysis = minimax.getAnalysis(boardId)

    @PostMapping("/minimax/preview")
    public suspend fun preview(
        @RequestBody deal: Deal,
    ): MinimaxTable = minimax.preview(deal)
}

package thor.bridge_tournament.presentation.rest

import jakarta.validation.Valid
import jakarta.validation.constraints.Positive
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import thor.bridge_tournament.core.port.dto.board.BoardEntryDto
import thor.bridge_tournament.core.port.input.BoardEntryService
import thor.bridge_tournament.presentation.rest.dto.BoardEntryRequest
import thor.bridge_tournament.presentation.rest.dto.BoardEntryResponse
import java.util.UUID

@RestController
@RequestMapping("/boards/{boardId}/entries")
class BoardEntryController(
    private val boardEntryService: BoardEntryService,
) {
    @PostMapping("/{userId}/mp")
    fun addBoardEntryMp(
        @PathVariable @Positive boardId: Int,
        @PathVariable userId: UUID,
        @Valid @RequestBody request: BoardEntryRequest,
    ): BoardEntryResponse = BoardEntryResponse.fromDto(boardEntryService.addBoardEntryMp(userId, boardId, request.toDto()))

    @PostMapping("/{userId}/imps")
    fun addBoardEntryImps(
        @PathVariable @Positive boardId: Int,
        @PathVariable userId: UUID,
        @Valid @RequestBody request: BoardEntryRequest,
        @RequestParam(required = false) throwAwayPercent: Double?,
    ): BoardEntryResponse =
        BoardEntryResponse.fromDto(
            boardEntryService.addBoardEntryImps(
                userId,
                boardId,
                request.toDto(),
                throwAwayPercent,
            ),
        )

    @GetMapping
    fun getProtocol(
        @PathVariable @Positive boardId: Int,
    ): List<BoardEntryDto> = boardEntryService.getBoardEntries(boardId)

    @GetMapping("/scores")
    public fun getScoredProtocol(
        @PathVariable @Positive boardId: Int,
        @RequestParam countType: String,
    ): List<BoardEntryResponse.ProtocolRow> = BoardEntryResponse.protocolRows(boardEntryService.getScoredBoardEntries(boardId, countType))

    @DeleteMapping("/{entryId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public fun deleteBoardEntry(
        @PathVariable @Positive boardId: Int,
        @PathVariable entryId: UUID,
    ): Unit = boardEntryService.deleteBoardEntry(boardId, entryId)
}

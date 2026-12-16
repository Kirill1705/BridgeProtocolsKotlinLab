package thor.bridge_tournament.presentation.rest.dto

import thor.bridge_tournament.core.port.dto.board.BoardEntryDto
import thor.bridge_tournament.core.port.dto.board.PairBoardResult
import java.util.UUID

data class BoardEntryResponse(
    val entryId: UUID,
    val countType: String,
    val points: Int,
    val duplicatePoints: Double,
    val protocol: List<ProtocolRow>,
) {
    data class ProtocolRow(
        val entry: BoardEntryDto,
        val duplicatePoints: Double,
    )

    companion object {
        public fun protocolRows(protocol: Map<BoardEntryDto, Double>): List<ProtocolRow> =
            protocol.entries
                .map { ProtocolRow(it.key, it.value) }
                .sortedBy { it.entry.id }

        fun fromDto(result: PairBoardResult): BoardEntryResponse =
            BoardEntryResponse(
                result.entryId,
                result.countType,
                result.points,
                result.duplicatePoints,
                protocolRows(result.protocol),
            )
    }
}

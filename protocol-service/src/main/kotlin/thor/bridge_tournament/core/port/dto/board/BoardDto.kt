package thor.bridge_tournament.core.port.dto.board

data class BoardDto(
    val id: Int?,
    val number: Int,
    val dealer: String,
    val vulnerable: String,
)

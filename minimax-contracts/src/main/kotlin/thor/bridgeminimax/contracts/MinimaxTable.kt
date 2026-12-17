package thor.bridgeminimax.contracts

data class MinimaxTable(
    val north: TrickCounts,
    val east: TrickCounts,
    val south: TrickCounts,
    val west: TrickCounts,
)

data class TrickCounts(
    val clubs: Int,
    val diamonds: Int,
    val hearts: Int,
    val spades: Int,
    val noTrump: Int,
) {
    init {
        require(listOf(clubs, diamonds, hearts, spades, noTrump).all { it in 0..13 }) {
            "Trick counts must be between 0 and 13"
        }
    }
}

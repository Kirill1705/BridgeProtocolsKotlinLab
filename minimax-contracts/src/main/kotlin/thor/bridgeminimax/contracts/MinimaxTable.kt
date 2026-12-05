package thor.bridgeminimax.contracts

public data class MinimaxTable(
    public val north: TrickCounts,
    public val east: TrickCounts,
    public val south: TrickCounts,
    public val west: TrickCounts,
)

public data class TrickCounts(
    public val clubs: Int,
    public val diamonds: Int,
    public val hearts: Int,
    public val spades: Int,
    public val noTrump: Int,
) {
    init {
        require(listOf(clubs, diamonds, hearts, spades, noTrump).all { it in 0..13 }) {
            "Trick counts must be between 0 and 13"
        }
    }
}

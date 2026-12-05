package thor.bridgeminimax.contracts

import java.util.Locale

public data class Deal(
    public val north: String,
    public val east: String,
    public val south: String,
    public val west: String,
) {
    public fun validated(): Deal {
        val normalized = Deal(normalize(north), normalize(east), normalize(south), normalize(west))
        val seen: MutableSet<String> = mutableSetOf()
        for ((direction, hand) in listOf(
            "N" to normalized.north,
            "E" to normalized.east,
            "S" to normalized.south,
            "W" to normalized.west,
        )) {
            val suits: List<String> = hand.split('.')
            require(suits.size == SUITS.length && suits.sumOf(String::length) == CARDS_PER_HAND) {
                "Hand $direction must contain 13 cards in PBN suit order S.H.D.C"
            }
            for ((index, cards) in suits.withIndex()) {
                for (rank in cards) {
                    require(rank in RANKS) { "Invalid card rank '$rank' in hand $direction" }
                    val card: String = "${SUITS[index]}$rank"
                    require(seen.add(card)) { "Card $card appears more than once" }
                }
            }
        }
        return normalized
    }

    public fun toPbn(): String = "N:$north $east $south $west"

    private fun normalize(hand: String): String = hand.trim().uppercase(Locale.ROOT)

    private companion object {
        private const val SUITS: String = "SHDC"
        private const val RANKS: String = "AKQJT98765432"
        private const val CARDS_PER_HAND: Int = 13
    }
}

package thor.bridgeclient

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
public data class Board(
    public val id: Int,
    public val number: Int,
    public val dealer: String,
    public val vulnerable: String,
)

@Serializable
public data class Player(
    public val id: String,
    public val name: String,
    public val surname: String,
) {
    public val fullName: String get() = "$name $surname"
}

@Serializable
public data class Entry(
    public val id: String,
    public val writer: Player,
    public val contract: String,
    public val declarer: String? = null,
    public val lead: String? = null,
    public val result: Int,
    public val points: Int,
)

@Serializable
public data class EntryRequest(
    public val contract: String,
    public val declarer: String? = null,
    public val lead: String? = null,
    public val result: Int,
) {
    public fun matches(entry: Entry): Boolean =
        contract.equals(entry.contract, ignoreCase = true) && declarer.equals(entry.declarer, ignoreCase = true) &&
            lead.equals(entry.lead, ignoreCase = true) && result == entry.result
}

@Serializable
public data class ScoredEntry(
    public val entry: Entry,
    public val duplicatePoints: Double,
)

public enum class ScoringMode(
    public val writePath: String,
    public val label: String,
) {
    MP("mp", "MP"),
    IMP("imps", "ИМПы"),
}

public data class Protocol(
    public val board: Board,
    public val entries: List<ScoredEntry>,
    public val players: List<Player>,
    public val scoring: ScoringMode,
)

public enum class Direction(
    public val label: String,
) {
    N("Север"),
    E("Восток"),
    S("Юг"),
    W("Запад"),
    ;

    public companion object {
        public fun fromWire(value: String): Direction = valueOf(value.uppercase())
    }
}

public const val EXACT_RESULT: String = "="

public fun formatResult(result: Int): String =
    when {
        result == 0 -> EXACT_RESULT
        result > 0 -> "+$result"
        else -> result.toString()
    }

private const val CARD_RANKS = "AKQJT98765432"
private const val CARDS_PER_HAND = 13

@Serializable
public data class Deal(
    public val north: String = "",
    public val east: String = "",
    public val south: String = "",
    public val west: String = "",
) {
    public fun hand(direction: Direction): String =
        when (direction) {
            Direction.N -> north
            Direction.E -> east
            Direction.S -> south
            Direction.W -> west
        }

    public fun withHand(
        direction: Direction,
        hand: String,
    ): Deal =
        when (direction) {
            Direction.N -> copy(north = hand)
            Direction.E -> copy(east = hand)
            Direction.S -> copy(south = hand)
            Direction.W -> copy(west = hand)
        }

    public fun errors(): Map<Direction, String> {
        val errors: MutableMap<Direction, String> = mutableMapOf()
        val owners: MutableMap<String, Direction> = mutableMapOf()
        for (direction in Direction.entries) {
            val suits: List<String> = hand(direction).trim().uppercase().split('.')
            if (suits.size != Strain.pbnOrder.size || suits.sumOf(String::length) != CARDS_PER_HAND) {
                errors[direction] = "Нужно 13 карт в четырёх группах: ${Strain.pbnOrder.joinToString(".", transform = Strain::label)}"
                continue
            }
            for ((index, suit) in suits.withIndex()) {
                for (rank in suit) {
                    if (rank !in CARD_RANKS) {
                        errors[direction] = "Используйте A, K, Q, J, T и цифры от 2 до 9"
                        continue
                    }
                    val card: String = "${Strain.pbnOrder[index].label}$rank"
                    val owner: Direction? = owners[card]
                    if (owner == null) {
                        owners[card] = direction
                    } else {
                        errors.putIfAbsentForHand(owner, card)
                        errors.putIfAbsentForHand(direction, card)
                    }
                }
            }
        }
        return errors
    }

    private fun MutableMap<Direction, String>.putIfAbsentForHand(
        direction: Direction,
        card: String,
    ) {
        if (direction !in this) set(direction, "Карта $card встречается дважды")
    }
}

@Serializable
public data class TrickTable(
    public val north: TrickCounts,
    public val east: TrickCounts,
    public val south: TrickCounts,
    public val west: TrickCounts,
) {
    public fun rows(): List<Pair<Direction, TrickCounts>> =
        listOf(Direction.N to north, Direction.E to east, Direction.S to south, Direction.W to west)
}

@Serializable
public data class TrickCounts(
    public val spades: Int,
    public val hearts: Int,
    public val diamonds: Int,
    public val clubs: Int,
    public val noTrump: Int,
) {
    public fun values(): List<Int> = listOf(spades, hearts, diamonds, clubs, noTrump)
}

@Serializable
public enum class AnalysisStatus {
    PENDING,
    READY,
    FAILED,
}

public enum class CalculationError {
    INVALID_DEAL,
    TIMEOUT,
    OVERLOADED,
    DDS_UNAVAILABLE,
}

@Serializable
public data class DealAnalysis(
    public val status: AnalysisStatus,
    public val table: TrickTable? = null,
    @SerialName("error") private val errorCode: String? = null,
) {
    public val error: CalculationError? get() = CalculationError.entries.firstOrNull { it.name == errorCode }
}

public enum class Strain(
    public val label: String,
) {
    C("♣"),
    D("♦"),
    H("♥"),
    S("♠"),
    NT("БК"),
    ;

    public companion object {
        public val pbnOrder: List<Strain> = listOf(S, H, D, C)

        public fun fromSuitCode(code: Char): Strain? = pbnOrder.firstOrNull { it.name.single() == code.uppercaseChar() }

        public fun fromContract(contract: String): Strain? {
            val code: String = contract.drop(1).uppercase().trimEnd('X')
            return entries.firstOrNull { it.name == code }
        }
    }
}

public data class EntryDraft(
    public val playerId: String = "",
    public val passed: Boolean = false,
    public val level: Int = 1,
    public val strain: Strain = Strain.C,
    public val modifier: String = "",
    public val declarer: Direction = Direction.N,
    public val lead: String = "",
    public val result: String = EXACT_RESULT,
) {
    public val resultRange: IntRange get() = -(level + 6)..(7 - level)

    public val leadError: String?
        get() {
            val card: String = lead.trim().uppercase()
            if (passed || card.isEmpty()) return null
            val validRank: Boolean = card.drop(1).let { it == "10" || (it.length == 1 && it.first() in CARD_RANKS) }
            return if (Strain.fromSuitCode(card.first()) != null && validRank) {
                null
            } else {
                "Укажите масть и ранг, например cK"
            }
        }

    public val resultError: String?
        get() =
            if (passed || resultValue?.let { it in resultRange } == true) {
                null
            } else {
                "Допустимо от ${formatResult(resultRange.first)} до ${formatResult(resultRange.last)}"
            }

    private val resultValue: Int? get() = if (result == EXACT_RESULT) 0 else result.toIntOrNull()

    public fun request(): EntryRequest? {
        if (playerId.isEmpty() || leadError != null || resultError != null) return null
        if (passed) return EntryRequest(contract = "pass", result = 0)
        val input: String = lead.trim().uppercase().replace("T", "10")
        val card: String? = input.takeIf(String::isNotEmpty)?.let { it.first().lowercaseChar() + it.drop(1) }
        return EntryRequest("$level${strain.name}$modifier", declarer.name, card, requireNotNull(resultValue))
    }

    public companion object {
        public fun from(entry: Entry): EntryDraft {
            if (entry.contract.equals("pass", ignoreCase = true)) return EntryDraft(playerId = entry.writer.id, passed = true)
            val contract: String = entry.contract.uppercase()
            val strain: Strain = requireNotNull(Strain.fromContract(contract))
            return EntryDraft(
                playerId = entry.writer.id,
                level = contract.first().digitToInt(),
                strain = strain,
                modifier = contract.drop(1 + strain.name.length),
                declarer = Direction.fromWire(requireNotNull(entry.declarer)),
                lead = entry.lead.orEmpty(),
                result = formatResult(entry.result),
            )
        }
    }
}

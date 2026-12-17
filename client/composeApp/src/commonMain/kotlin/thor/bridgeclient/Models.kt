package thor.bridgeclient

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

private const val PASS_CONTRACT = "pass"

@Serializable
data class Board(
    val id: Int,
    val number: Int,
    val dealer: String,
    val vulnerable: String,
)

@Serializable
data class Player(
    val id: String,
    val name: String,
    val surname: String,
) {
    val fullName: String get() = "$name $surname"
}

@Serializable
data class Entry(
    val id: String,
    val writer: Player,
    val contract: String,
    val declarer: String? = null,
    val lead: String? = null,
    val result: Int,
    val points: Int,
)

@Serializable
data class EntryRequest(
    val contract: String,
    val declarer: String? = null,
    val lead: String? = null,
    val result: Int,
) {
    fun matches(entry: Entry): Boolean =
        contract.equals(entry.contract, ignoreCase = true) && declarer.equals(entry.declarer, ignoreCase = true) &&
            lead.equals(entry.lead, ignoreCase = true) && result == entry.result
}

@Serializable
data class ScoredEntry(
    val entry: Entry,
    val duplicatePoints: Double,
)

enum class ScoringMode(
    val writePath: String,
    val label: String,
) {
    MP("mp", "MP"),
    IMP("imps", "ИМПы"),
}

data class Protocol(
    val board: Board,
    val entries: List<ScoredEntry>,
    val players: List<Player>,
    val scoring: ScoringMode,
)

enum class Direction(
    val label: String,
) {
    N("Север"),
    E("Восток"),
    S("Юг"),
    W("Запад"),
    ;

    companion object {
        fun fromWire(value: String): Direction = valueOf(value.uppercase())
    }
}

const val EXACT_RESULT: String = "="

fun formatResult(result: Int): String =
    when {
        result == 0 -> EXACT_RESULT
        result > 0 -> "+$result"
        else -> result.toString()
    }

private const val CARD_RANKS = "AKQJT98765432"
private const val CARDS_PER_HAND = 13

@Serializable
data class Deal(
    val north: String = "",
    val east: String = "",
    val south: String = "",
    val west: String = "",
) {
    fun hand(direction: Direction): String =
        when (direction) {
            Direction.N -> north
            Direction.E -> east
            Direction.S -> south
            Direction.W -> west
        }

    fun withHand(
        direction: Direction,
        hand: String,
    ): Deal =
        when (direction) {
            Direction.N -> copy(north = hand)
            Direction.E -> copy(east = hand)
            Direction.S -> copy(south = hand)
            Direction.W -> copy(west = hand)
        }

    fun errors(): Map<Direction, String> {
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
data class TrickTable(
    val north: TrickCounts,
    val east: TrickCounts,
    val south: TrickCounts,
    val west: TrickCounts,
) {
    fun rows(): List<Pair<Direction, TrickCounts>> =
        listOf(Direction.N to north, Direction.E to east, Direction.S to south, Direction.W to west)
}

@Serializable
data class TrickCounts(
    val spades: Int,
    val hearts: Int,
    val diamonds: Int,
    val clubs: Int,
    val noTrump: Int,
) {
    fun values(): List<Int> = listOf(spades, hearts, diamonds, clubs, noTrump)
}

@Serializable
enum class AnalysisStatus {
    PENDING,
    READY,
    FAILED,
}

enum class CalculationError {
    INVALID_DEAL,
    TIMEOUT,
    OVERLOADED,
    DDS_UNAVAILABLE,
}

@Serializable
data class DealAnalysis(
    val status: AnalysisStatus,
    val table: TrickTable? = null,
    @SerialName("error") private val errorCode: String? = null,
) {
    val error: CalculationError? get() = CalculationError.entries.firstOrNull { it.name == errorCode }
}

enum class Strain(
    val label: String,
) {
    C("♣"),
    D("♦"),
    H("♥"),
    S("♠"),
    NT("БК"),
    ;

    companion object {
        val pbnOrder: List<Strain> = listOf(S, H, D, C)

        fun fromSuitCode(code: Char): Strain? = pbnOrder.firstOrNull { it.name.single() == code.uppercaseChar() }

        fun fromContract(contract: String): Strain? {
            val code: String = contract.drop(1).uppercase().trimEnd('X')
            return entries.firstOrNull { it.name == code }
        }
    }
}

data class EntryDraft(
    val playerId: String = "",
    val passed: Boolean = false,
    val level: Int = 1,
    val strain: Strain = Strain.C,
    val modifier: String = "",
    val declarer: Direction = Direction.N,
    val lead: String = "",
    val result: String = EXACT_RESULT,
) {
    val resultRange: IntRange get() = -(level + 6)..(7 - level)

    val leadError: String?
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

    val resultError: String?
        get() =
            if (passed || resultValue?.let { it in resultRange } == true) {
                null
            } else {
                "Допустимо от ${formatResult(resultRange.first)} до ${formatResult(resultRange.last)}"
            }

    private val resultValue: Int? get() = if (result == EXACT_RESULT) 0 else result.toIntOrNull()

    fun request(): EntryRequest? {
        if (playerId.isEmpty() || leadError != null || resultError != null) return null
        if (passed) return EntryRequest(contract = PASS_CONTRACT, result = 0)
        val input: String = lead.trim().uppercase().replace("T", "10")
        val card: String? = input.takeIf(String::isNotEmpty)?.let { it.first().lowercaseChar() + it.drop(1) }
        return EntryRequest("$level${strain.name}$modifier", declarer.name, card, requireNotNull(resultValue))
    }

    companion object {
        fun from(entry: Entry): EntryDraft {
            if (entry.contract.equals(PASS_CONTRACT, ignoreCase = true)) return EntryDraft(playerId = entry.writer.id, passed = true)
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

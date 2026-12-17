package thor.bridge_tournament.core.domain.tournament

import thor.bridge_tournament.core.domain.board.BoardEntry
import thor.bridge_tournament.core.exception.DomainValidationException
import kotlin.math.abs

class MedianImpsCalculator(
    private val throwAway: Double,
    private val translationScale: ImpTranslationScale,
) : BoardCalculator {
    init {
        if (!throwAway.isFinite() || throwAway < 0 || throwAway >= 0.5) {
            throw DomainValidationException("The value for ignoring unusual results should be between 0 and 0.5")
        }
    }

    constructor(translationScale: ImpTranslationScale) : this(0.0, translationScale)

    override fun calculate(entries: List<BoardEntry>): Map<BoardEntry, Double> {
        val result = mutableMapOf<BoardEntry, Double>()
        val grouped = groupByBoard(entries)
        for (entryList in grouped) {
            val avg = countAverage(entryList)
            for (entry in entryList) {
                val diff = entry.points - avg
                val imps = translationScale.translate(abs(diff))
                result[entry] = (if (diff < 0) -imps else imps).toDouble()
            }
        }
        return result
    }

    private fun groupByBoard(entries: List<BoardEntry>): Collection<List<BoardEntry>> = entries.groupBy { it.board.id }.values

    private fun countAverage(entries: List<BoardEntry>): Int {
        val realEntries = entries.sortedBy { it.points }
        val throwCount = (realEntries.size * throwAway).toInt()
        val includedEntries = realEntries.subList(throwCount, realEntries.size - throwCount)
        return includedEntries.sumOf(BoardEntry::points) / includedEntries.size
    }
}

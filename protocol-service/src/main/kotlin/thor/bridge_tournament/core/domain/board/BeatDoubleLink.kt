package thor.bridge_tournament.core.domain.board

import thor.bridge_tournament.core.domain.Contract

private const val REDOUBLED_PENALTY_MULTIPLIER = 2
private const val ADDITIONAL_DOUBLED_UNDERTRICK_PENALTY = 300

private val NonVulnerableDoubledPenaltyTotals = listOf(100, 300, 500)
private val VulnerableDoubledPenaltyTotals = listOf(200, 500)

class BeatDoubleLink : BaseBoardCalculatorLink() {
    override fun calculate(
        board: Board,
        declarer: Direction?,
        contract: Contract,
        result: Int,
    ): Int {
        if (result < 0 && contract.modifier != Modifier.PASS) {
            val direction = requireNotNull(declarer)
            val penalties =
                if (isVulnerable(direction, board.vulnerable)) VulnerableDoubledPenaltyTotals else NonVulnerableDoubledPenaltyTotals
            val doubledPoints = calculatePenalty(-result, penalties)
            val points =
                if (contract.modifier == Modifier.REDOUBLE) doubledPoints * REDOUBLED_PENALTY_MULTIPLIER else doubledPoints
            return if (direction.isNS) -points else points
        }
        return callNext(board, declarer, contract, result)
    }

    private fun calculatePenalty(
        absResult: Int,
        results: List<Int>,
    ): Int {
        if (absResult <= results.size) {
            return results[absResult - 1]
        }
        return results.last() + ADDITIONAL_DOUBLED_UNDERTRICK_PENALTY * (absResult - results.size)
    }
}

package thor.bridge_tournament.core.domain.board

import thor.bridge_tournament.core.domain.Contract

private const val VULNERABLE_UNDOUBLED_UNDERTRICK_PENALTY = 100
private const val NON_VULNERABLE_UNDOUBLED_UNDERTRICK_PENALTY = 50

class BeatLink : BaseBoardCalculatorLink() {
    override fun calculate(
        board: Board,
        declarer: Direction?,
        contract: Contract,
        result: Int,
    ): Int {
        if (result < 0 && contract.modifier == Modifier.PASS) {
            val direction = requireNotNull(declarer)
            val penaltyPerTrick =
                if (isVulnerable(direction, board.vulnerable)) {
                    VULNERABLE_UNDOUBLED_UNDERTRICK_PENALTY
                } else {
                    NON_VULNERABLE_UNDOUBLED_UNDERTRICK_PENALTY
                }
            val points = -result * penaltyPerTrick
            return if (direction.isNS) -points else points
        }
        return callNext(board, declarer, contract, result)
    }
}

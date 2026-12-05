package thor.bridgeminimax.contracts

import thor.bridgeminimax.grpc.MinimaxRequest
import thor.bridgeminimax.grpc.MinimaxResponse
import thor.bridgeminimax.grpc.Tricks

public fun Deal.toGrpc(): MinimaxRequest =
    MinimaxRequest
        .newBuilder()
        .setNorth(north)
        .setEast(east)
        .setSouth(south)
        .setWest(west)
        .build()

public fun MinimaxRequest.toDeal(): Deal = Deal(north, east, south, west)

public fun MinimaxTable.toGrpc(): MinimaxResponse =
    MinimaxResponse
        .newBuilder()
        .setNorth(north.toGrpc())
        .setEast(east.toGrpc())
        .setSouth(south.toGrpc())
        .setWest(west.toGrpc())
        .build()

public fun MinimaxResponse.toTable(): MinimaxTable {
    require(hasNorth() && hasEast() && hasSouth() && hasWest()) { "Incomplete minimax table" }
    return MinimaxTable(north.toCounts(), east.toCounts(), south.toCounts(), west.toCounts())
}

private fun TrickCounts.toGrpc(): Tricks =
    Tricks
        .newBuilder()
        .setClubs(clubs)
        .setDiamonds(diamonds)
        .setHearts(hearts)
        .setSpades(spades)
        .setNoTrump(noTrump)
        .build()

private fun Tricks.toCounts(): TrickCounts = TrickCounts(clubs, diamonds, hearts, spades, noTrump)

package com.donuts.game

import android.graphics.RectF
import android.os.SystemClock

// The board for TalkBack, donut by donut (B54). Every cell is a node that names its donut, row and column. A
// double-tap starts a chain or adds to it through reachCell, the same rules as a finger; a double-tap on the
// chain's last donut lets go, which pops three or more, or a lone bubble.

internal const val ACCESS_CELL = 4000   // + row * columns + column

private val WAYS = listOf(
    Triple(-1, 0, "above"), Triple(-1, 1, "above right"), Triple(0, 1, "right"), Triple(1, 1, "below right"),
    Triple(1, 0, "below"), Triple(1, -1, "below left"), Triple(0, -1, "left"), Triple(-1, -1, "above left"))

internal fun typeWord(t: DonutType): String = t.name.lowercase()

internal fun GameView.boardWords(): String =
    "Donut board, ${board.cols} by ${board.rows}. Double-tap a donut to start a chain, then its neighbours of the " +
        "same kind. Double-tap the last one again to pop three or more."

internal fun GameView.cellWords(r: Int, c: Int): String {
    val cell = board.grid[r][c]
    val what = when {
        cell.isBubble -> "${typeWord(cell.type)} in a bubble"
        cell.isGolden -> "golden donut, goes with any kind"
        else -> typeWord(cell.type)
    }
    return "${what.replaceFirstChar { it.uppercase() }}, row ${r + 1}, column ${c + 1}"
}

internal fun GameView.boardNodes(out: MutableList<AccessNode>) {
    for (r in 0 until board.rows) for (c in 0 until board.cols) {
        val left = boardLeft + c * cellSize; val top = boardTop + r * cellSize
        out += accessNode(ACCESS_CELL + r * board.cols + c, cellWords(r, c),
            RectF(left, top, left + cellSize, top + cellSize), selected = Pair(r, c) in dragChain, act = { pressCell(r, c) })
    }
}

/** Lets a chain that stands without a finger go, unpopped: a panel is about to cover the board. */
internal fun GameView.dropChain() {
    dragChain.clear(); chainPings.clear(); rejectedCell = null; chainLooped = false
}

/** A double-tap on a donut: start the chain, carry it on, or let go on its last donut. */
internal fun GameView.pressCell(r: Int, c: Int) {
    finishLift()
    if (animPhase != AnimPhase.IDLE || shuffleAnimMs >= 0 || noMovesWarningMs >= 0) {
        accessVoice("Wait, the donuts are moving."); return
    }
    val cell = Pair(r, c)
    when {
        dragChain.isEmpty() -> startChain(r, c)
        cell == dragChain.last() || (chainLooped && cell in dragChain) -> handleUp()
        chainLooped -> accessVoice("The ring is closed. Double-tap a donut in it to pop.")
        dragChain.size == 1 && !adjacent8(dragChain[0].first, dragChain[0].second, r, c) -> startChain(r, c)
        else -> extendChain(cell)
    }
}

private fun GameView.startChain(r: Int, c: Int) {
    handleDown(boardLeft + (c + 0.5f) * cellSize, boardTop + (r + 0.5f) * cellSize)
    val bubble = if (board.grid[r][c].isBubble) "Double-tap it again to pop the bubble. " else ""
    accessVoice("Chain started: ${kindOf(dragChain)}. $bubble${waysOn()}")
}

private fun GameView.extendChain(cell: Pair<Int, Int>) {
    lastActionMs = SystemClock.elapsedRealtime()
    rejectedCell = null                      // a second try at the same donut shakes its head again
    val before = dragChain.size
    val last = dragChain.last()
    reachCell(cell)
    val n = dragChain.size
    accessVoice(when {
        chainLooped -> "Ring closed, ${donutsWord(n)}. Double-tap it again to pop."
        n > before -> "$n in the chain. " + (if (n >= 3) "Double-tap it again to pop. " else "") + waysOn()
        n < before -> "One taken back, $n in the chain."
        cell in dragChain -> "Already in the chain."
        !adjacent8(last.first, last.second, cell.first, cell.second) ->
            "Too far from the last donut, row ${last.first + 1}, column ${last.second + 1}."
        else -> "That is ${typeWord(board.grid[cell.first][cell.second].type)}, the chain is ${kindOf(dragChain)}."
    })
}

/** Where the chain can go from its last donut: "Next: right, below left." */
private fun GameView.waysOn(): String {
    val (r, c) = dragChain.last()
    val types = dragChain.map { (a, b) -> board.grid[a][b].type }
    val golden = dragChain.map { (a, b) -> board.grid[a][b].isGolden }
    val ways = WAYS.filter { (dr, dc, _) ->
        val nr = r + dr; val nc = c + dc
        inBounds(nr, nc) && Pair(nr, nc) !in dragChain &&
            board.grid[nr][nc].let { ChainRules.accepts(types, golden, it.type, it.isGolden) }
    }.map { it.third }
    return if (ways.isEmpty()) "No matching neighbour." else "Next: ${ways.joinToString(", ")}."
}

/** The kind a chain counts as: its first donut that is not golden. */
private fun GameView.kindOf(cells: List<Pair<Int, Int>>): String =
    cells.map { (r, c) -> board.grid[r][c] }.firstOrNull { !it.isGolden }?.let { typeWord(it.type) } ?: "golden"

/** What a pop takes; read before the board changes. */
internal fun GameView.popWords(result: ChainResult): String {
    val n = result.chainCells.size; val more = result.bonusCells.size
    if (result.powerUp == PowerUp.BUBBLE) return "Bubble popped, ${donutsWord(n + more)}."
    return "$n ${kindOf(result.chainCells)} donuts popped" + (if (more > 0) ", and $more more." else ".")
}

/** The chain that stands without a finger, told when something beside its donuts is pressed; null once it is gone. */
internal fun GameView.chainWords(): String? {
    val (r, c) = dragChain.lastOrNull() ?: return null
    val on = when {
        chainLooped         -> "Double-tap a donut in the ring to pop."
        dragChain.size >= 3 -> "Double-tap the last one to pop. ${waysOn()}"
        else                -> waysOn()
    }
    return "Your chain: ${donutsWord(dragChain.size)}, ${kindOf(dragChain)}, the last in row ${r + 1}, column ${c + 1}. $on"
}

/** The hint on the board in words; null without one. */
internal fun GameView.hintWords(): String? = hintCells.takeIf { it.isNotEmpty() }?.let { cells ->
    "Hint: ${kindOf(cells)}, " + cells.joinToString(", ") { (r, c) -> "row ${r + 1} column ${c + 1}" } + "."
}

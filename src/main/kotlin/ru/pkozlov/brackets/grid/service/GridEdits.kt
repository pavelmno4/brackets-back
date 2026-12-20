package ru.pkozlov.brackets.grid.service

import ru.pkozlov.brackets.app.exception.InvalidInputException
import ru.pkozlov.brackets.app.exception.StateConflictException
import ru.pkozlov.brackets.app.utils.bfs
import ru.pkozlov.brackets.grid.dto.Node
import java.util.UUID

// Work on copies so Exposed can compare the new JSON with the original value.
private fun Node.snapshot(): Node = copy(left = left?.snapshot(), right = right?.snapshot())

private fun Node.pathTo(id: UUID): List<Node>? {
    if (this.id == id) return listOf(this)
    val path = left?.pathTo(id) ?: right?.pathTo(id) ?: return null
    return path + this
}

internal fun List<Node>.selectWinner(matchId: UUID, winnerId: UUID): List<Node> {
    val roots = map { it.snapshot() }
    val path = roots.firstNotNullOfOrNull { it.pathTo(matchId) }
        ?: throw InvalidInputException("Unknown match")
    val match = path.first()
    val children = listOfNotNull(match.left, match.right)
    val winner = children.singleOrNull { it.id == winnerId }
        ?: throw InvalidInputException("Winner must be a child of the match")
    if (children.size != 2 || children.any { it.participant == null }) {
        throw StateConflictException("Both opponents must be known")
    }
    if (match.participant?.id == winner.participant?.id) return this

    children.forEach { it.participant = it.participant?.copy(winner = it === winner) }
    match.participant = winner.participant?.copy(winner = false)
    // A changed opponent invalidates every subsequent result on this branch.
    for (parent in path.drop(1)) {
        parent.participant = null
        listOfNotNull(parent.left, parent.right).forEach {
            it.participant = it.participant?.copy(winner = false)
        }
    }
    return roots
}

internal fun List<Node>.swap(firstId: UUID, secondId: UUID): List<Node> {
    val roots = map { it.snapshot() }
    val paths = listOf(firstId, secondId).map { id ->
        roots.firstNotNullOfOrNull { it.pathTo(id) }
            ?: throw InvalidInputException("Unknown position")
    }
    if (firstId == secondId || paths[0].last() !== paths[1].last()) {
        throw InvalidInputException("Select distinct positions in the same tree")
    }
    val (first, second) = paths.map { path ->
        val node = path.first()
        // A seeded bye can have two empty children.
        if (node.participant == null || node.left?.participant != null || node.right?.participant != null) {
            throw InvalidInputException("Only starting positions can be swapped")
        }
        if (path.drop(1).any { it.participant != null }) {
            throw StateConflictException("Cannot swap after a result has been recorded")
        }
        node
    }
    val previous = first.participant
    first.participant = second.participant
    second.participant = previous
    return roots
}

internal fun List<Node>.validateMedalists(ids: List<UUID>) {
    val participants = flatMap { root ->
        root.bfs<UUID> { result, node -> node.participant?.id?.let(result::add) }
    }.toSet()
    if (ids.distinct().size != ids.size || !participants.containsAll(ids)) {
        throw InvalidInputException("Medalists must be distinct participants of this grid")
    }
}

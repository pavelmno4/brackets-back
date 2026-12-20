package ru.pkozlov.brackets.grid

import ru.pkozlov.brackets.app.exception.InvalidInputException
import ru.pkozlov.brackets.app.exception.StateConflictException
import ru.pkozlov.brackets.grid.dto.Node
import ru.pkozlov.brackets.grid.dto.Participant
import ru.pkozlov.brackets.grid.service.selectWinner
import ru.pkozlov.brackets.grid.service.swap
import java.util.UUID.randomUUID
import kotlin.test.*

class GridEditsTest {
    private fun seed() = Node(randomUUID(), Participant(randomUUID(), "A", "B", "", "team", false))
    private val a = seed()
    private val b = seed()
    private val semi = Node(randomUUID(), left = a, right = b)
    private val final = Node(randomUUID(), left = semi, right = seed())
    private val grid = listOf(final)

    @Test
    fun `swap never drops a seed or mutates original nodes`() {
        val swapped = grid.swap(a.id, b.id).single().left!!
        assertEquals(a.participant, swapped.right?.participant)
        assertEquals(b.participant, swapped.left?.participant)
        assertFailsWith<InvalidInputException> { grid.swap(a.id, randomUUID()) }
        assertFailsWith<InvalidInputException> { grid.swap(a.id, a.id) }
        assertFailsWith<InvalidInputException> { listOf(semi, requireNotNull(final.right)).swap(a.id, requireNotNull(final.right).id) }
        assertNotNull(a.participant)
    }

    @Test
    fun `correction invalidates final while replay is idempotent`() {
        assertFailsWith<StateConflictException> { grid.selectWinner(final.id, semi.id) }
        assertFailsWith<InvalidInputException> { grid.selectWinner(semi.id, randomUUID()) }
        val finished = grid.selectWinner(semi.id, a.id).selectWinner(final.id, semi.id)
        assertEquals(finished, finished.selectWinner(semi.id, a.id))
        assertFailsWith<StateConflictException> { finished.swap(a.id, b.id) }
        val corrected = finished.selectWinner(semi.id, b.id).single()
        assertNull(corrected.participant)
        assertEquals(b.participant, corrected.left?.participant)
        assertEquals(a.participant, finished.single().participant)
    }
}

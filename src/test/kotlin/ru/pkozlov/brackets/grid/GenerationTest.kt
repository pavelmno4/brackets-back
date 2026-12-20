package ru.pkozlov.brackets.grid

import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.server.testing.*
import kotlin.test.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import ru.pkozlov.brackets.app.dto.AgeCategory
import ru.pkozlov.brackets.app.dto.WeightCategory
import ru.pkozlov.brackets.app.enumeration.Gender
import ru.pkozlov.brackets.app.exception.InvalidInputException
import ru.pkozlov.brackets.app.utils.bfs
import ru.pkozlov.brackets.competition.initPlugins
import ru.pkozlov.brackets.competition.repository.CompetitionRepositoryImpl
import ru.pkozlov.brackets.grid.domain.Grid
import ru.pkozlov.brackets.grid.dto.Node
import ru.pkozlov.brackets.grid.dto.PatchGridMedalistsDto
import ru.pkozlov.brackets.grid.repository.GridRepository
import ru.pkozlov.brackets.grid.repository.GridRepositoryImpl
import ru.pkozlov.brackets.grid.service.DendrogramComponent
import ru.pkozlov.brackets.grid.service.GridService
import ru.pkozlov.brackets.participant.domain.Participant
import ru.pkozlov.brackets.participant.domain.Team
import ru.pkozlov.brackets.participant.dto.ParticipantDto
import ru.pkozlov.brackets.participant.dto.criteria.WeightCategoryCriteria
import ru.pkozlov.brackets.participant.repository.ParticipantRepositoryImpl
import java.time.LocalDate
import java.util.UUID

class GenerationTest {
    private val competition = UUID.fromString("eff81db2-e3f5-47eb-bdd8-827ed5dfb322")
    private val age = AgeCategory("2012-2011")
    private val birth = LocalDate.parse("2012-01-01")
    private val athletes = List(33) {
        ParticipantDto(UUID.randomUUID(), "A", "B", "", birth, Gender.MALE, age,
            WeightCategory("52"), 50.toBigDecimal(), null, null, null, "team${it % 2}")
    }

    @Test
    fun `every seed appears exactly once including byes`() {
        for (size in 0..32) {
            if (size == 3) continue
            val seeds = athletes.take(size)
            val roots = DendrogramComponent.createAndFill(seeds)
            assertEquals(if (size == 0) 0 else 1, roots.size)
            val nodes = roots.flatMap { it.bfs<Node> { all, node -> all.add(node) } }
            val ids = nodes.mapNotNull { it.participant?.id }
            assertEquals(size, ids.size)
            assertEquals(seeds.map { it.id }.toSet(), ids.toSet())
            assertEquals(nodes.size, nodes.distinctBy { it.id }.size)
            if (size == 8) {
                nodes.filter { it.left?.participant != null }.forEach {
                    assertNotEquals(it.left?.participant?.team, it.right?.participant?.team)
                }
            }
        }
        assertFailsWith<InvalidInputException> { DendrogramComponent.createAndFill(athletes) }
    }

    @Test
    fun `round robin schedules each pair once`() {
        val seeds = athletes.take(3)
        val pairs = DendrogramComponent.createAndFill(seeds).map {
            setOf(it.left!!.participant!!.id, it.right!!.participant!!.id)
        }
        assertEquals(3, pairs.size)
        assertEquals(seeds.map { omitted -> (seeds - omitted).map { it.id }.toSet() }.toSet(), pairs.toSet())
    }

    private fun service(repository: GridRepository = GridRepositoryImpl()) =
        GridService(repository, ParticipantRepositoryImpl(), CompetitionRepositoryImpl())

    private fun seed() = transaction {
        val club = Team.new { name = "Club" }
        for (category in listOf("52", "54")) {
            repeat(2) {
                Participant.new {
                    competitionId = competition
                    firstName = "A"
                    lastName = "B"
                    middleName = ""
                    birthDate = birth
                    gender = Gender.MALE
                    ageCategory = age
                    weightCategory = WeightCategory(category)
                    weight = 50.toBigDecimal()
                    team = club
                }
            }
        }
    }

    @Test
    fun `regeneration only replaces selected category and saves winner`() = testApplication {
        initPlugins()
        startApplication()
        seed()
        val service = service()
        val before = service.generateByCriteria(competition, emptySet())
        assertEquals(2, before.size)
        val category = WeightCategory("52")
        val fresh = service.generateByCriteria(competition, setOf(WeightCategoryCriteria(category))).single()
        val after = service.findBy(competition, null, null, null)
        assertEquals(2, after.size)
        assertTrue(before.single { it.weightCategory != category } in after)
        assertFalse(before.any { it.id == fresh.id })
        val match = fresh.dendrogram.single()
        val winner = requireNotNull(match.left)
        service.setWinnerForNode(competition, fresh.id, match.id, winner.id)
        val saved = service.findBy(competition, null, null, category).single()
        assertEquals(winner.participant, saved.dendrogram.single().participant)
    }

    @Test
    fun `only distinct grid members can receive medals and corrections clear standings`() = testApplication {
        initPlugins()
        startApplication()
        seed()
        val service = service()
        val grid = service.generateByCriteria(competition, emptySet()).first()
        val match = grid.dendrogram.single()
        val left = requireNotNull(match.left)
        val right = requireNotNull(match.right)
        val first = requireNotNull(left.participant).id
        val second = requireNotNull(right.participant).id
        val medals = PatchGridMedalistsDto(first, second, null)
        service.setWinnerForNode(competition, grid.id, match.id, left.id)
        service.patchMedalists(competition, grid.id, medals)
        for (invalid in listOf(first, UUID.randomUUID())) {
            assertFailsWith<InvalidInputException> {
                service.patchMedalists(competition, grid.id, medals.copy(secondPlaceParticipantId = invalid))
            }
        }
        assertEquals(first, service.setWinnerForNode(competition, grid.id, match.id, left.id)?.firstPlaceParticipantId)
        val corrected = requireNotNull(service.setWinnerForNode(competition, grid.id, match.id, right.id))
        assertNull(corrected.firstPlaceParticipantId)
        assertNull(corrected.secondPlaceParticipantId)
    }

    @Test
    fun `single generation without weight and mismatched grid paths preserve data`() = testApplication {
        initPlugins()
        startApplication()
        seed()
        val before = service().generateByCriteria(competition, emptySet())
        val response = client.post("/competitions/$competition/grids/single") {
            contentType(ContentType.Application.Json)
            setBody("""{"gender":"MALE","ageCategory":"2012-2011"}""")
        }
        assertEquals(HttpStatusCode.UnprocessableEntity, response.status)
        val grid = before.first()
        val match = grid.dendrogram.single()
        val wrongPath = "/competitions/${UUID.randomUUID()}/grids/${grid.id}/nodes/${match.id}/winner"
        val patch = client.patch(wrongPath) {
            contentType(ContentType.Application.Json)
            setBody("""{"winnerNodeId":"${match.left!!.id}"}""")
        }
        assertEquals(HttpStatusCode.NotFound, patch.status)
        assertEquals(before.toSet(), service().findBy(competition, null, null, null).toSet())
    }

    @Test
    fun `failure during second insert rolls back replacement and participant cleanup`() = testApplication {
        initPlugins()
        startApplication()
        seed()
        val before = service().generateByCriteria(competition, emptySet())
        val unweighed = transaction {
            Participant.all().first().apply { weight = null }.id.value
        }
        val real = GridRepositoryImpl()
        var attempts = 0
        val failing = object : GridRepository by real {
            override suspend fun create(init: Grid.() -> Unit): Grid {
                if (++attempts == 2) error("Second insert failed")
                return real.create(init)
            }
        }
        assertFailsWith<IllegalStateException> { service(failing).generateByCriteria(competition, emptySet()) }
        assertEquals(2, attempts)
        assertEquals(before.toSet(), service().findBy(competition, null, null, null).toSet())
        transaction { assertNotNull(Participant.findById(unweighed)) }
        service().generateByCriteria(competition, emptySet())
        transaction { assertNull(Participant.findById(unweighed)) }
    }
}

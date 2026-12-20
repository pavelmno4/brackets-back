package ru.pkozlov.brackets.grid.routing

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.plugins.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.koin.ktor.ext.inject
import ru.pkozlov.brackets.app.dto.AgeCategory
import ru.pkozlov.brackets.app.dto.WeightCategory
import ru.pkozlov.brackets.app.enumeration.Gender
import ru.pkozlov.brackets.app.exception.InvalidInputException
import ru.pkozlov.brackets.app.plugins.uuid
import ru.pkozlov.brackets.competition.service.CompetitionService
import ru.pkozlov.brackets.grid.dto.*
import ru.pkozlov.brackets.grid.mapper.asView
import ru.pkozlov.brackets.grid.service.GridService
import ru.pkozlov.brackets.participant.dto.criteria.*

private fun GenerateGridsDto.criteria() = setOfNotNull(
    GenderCriteria(gender), AgeCategoryCriteria(ageCategory), weightCategory?.let(::WeightCategoryCriteria)
)

fun Application.gridRoutes() {
    val service: GridService by inject()
    val competitions: CompetitionService by inject()

    routing {
        route("/competitions/{competitionId}/grids") {
            get {
                val id = call.uuid("competitionId")
                competitions.findById(id) ?: throw NotFoundException()
                val query = call.request.queryParameters
                val gender = query["gender"]?.let { value ->
                    Gender.entries.find { it.name == value } ?: throw BadRequestException("Invalid gender")
                }
                val grids = service.findBy(id, gender, query["ageCategory"]?.let(::AgeCategory),
                    query["weightCategory"]?.let(::WeightCategory))
                call.respond(grids.map(GridDto::asView))
            }
            authenticate("auth-session") {
                post {
                    val id = call.uuid("competitionId")
                    val request = call.receive<GenerateGridsDto>()
                    val grids = service.generateByCriteria(id, request.criteria())
                    call.respond(HttpStatusCode.Created, grids.map(GridDto::asView))
                }
                post("/single") {
                    val id = call.uuid("competitionId")
                    val request = call.receive<GenerateGridsDto>()
                    if (request.weightCategory == null) throw InvalidInputException("Weight category is required")
                    val grid = service.generateByCriteria(id, request.criteria()).single()
                    call.respond(HttpStatusCode.Created, grid.asView())
                }
                patch("/visibility") {
                    val id = call.uuid("competitionId")
                    competitions.findById(id) ?: throw NotFoundException()
                    val dto = call.receive<PatchGridsVisibility>()
                    val grids = service.patchGridsVisibility(id, dto.gender, dto.ageCategory, dto.weightCategory, dto.show)
                    call.respond(grids.map(GridDto::asView))
                }
                patch("/{gridId}/medalists") {
                    val grid = service.patchMedalists(call.uuid("competitionId"), call.uuid("gridId"), call.receive())
                    call.respond(grid?.asView() ?: throw NotFoundException())
                }
                patch("/{gridId}/nodes/swap") {
                    val grid = service.swapNodes(call.uuid("competitionId"), call.uuid("gridId"), call.receive())
                    call.respond(grid?.asView() ?: throw NotFoundException())
                }
                patch("/{gridId}/nodes/{nodeId}/winner") {
                    val grid = service.setWinnerForNode(
                        call.uuid("competitionId"), call.uuid("gridId"), call.uuid("nodeId"),
                        call.receive<PatchNodeWinnerDto>().winnerNodeId
                    )
                    call.respond(grid?.asView() ?: throw NotFoundException())
                }
            }
        }
    }
}

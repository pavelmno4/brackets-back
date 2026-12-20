package ru.pkozlov.brackets.participant.routing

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
import ru.pkozlov.brackets.app.plugins.uuid
import ru.pkozlov.brackets.competition.service.CompetitionService
import ru.pkozlov.brackets.participant.dto.CreateParticipantDto
import ru.pkozlov.brackets.participant.dto.ParticipantDto
import ru.pkozlov.brackets.participant.dto.PatchParticipantDto
import ru.pkozlov.brackets.participant.dto.criteria.*
import ru.pkozlov.brackets.participant.service.ParticipantService

fun Application.participantRoutes() {
    val competitionService: CompetitionService by inject()
    val participantService: ParticipantService by inject()

    routing {
        route("/competitions/{competitionId}/participants") {
            get {
                val id = call.uuid("competitionId")
                competitionService.findById(id) ?: throw NotFoundException()
                val query = call.request.queryParameters
                val criteria = setOfNotNull(
                    query["gender"]?.let { value ->
                        GenderCriteria(Gender.entries.find { it.name == value } ?: throw BadRequestException("Invalid gender"))
                    },
                    query["ageCategory"]?.let { AgeCategoryCriteria(AgeCategory(it)) },
                    query["weightCategory"]?.let { WeightCategoryCriteria(WeightCategory(it)) },
                    query["team"]?.let(::TeamCriteria)
                )
                call.respond(participantService.findAllByCriteria(id, criteria))
            }

            post {
                val id = call.uuid("competitionId")
                if (competitionService.isPassed(id)) return@post call.respond(HttpStatusCode.Forbidden)
                call.respond(HttpStatusCode.Created, participantService.create(id, call.receive<CreateParticipantDto>()))
            }

            authenticate("auth-session") {
                patch("/{id}") {
                    val id = call.uuid("competitionId")
                    if (competitionService.isPassed(id)) return@patch call.respond(HttpStatusCode.Forbidden)
                    val updated = participantService.update(id, call.uuid("id"), call.receive<PatchParticipantDto>())
                    call.respond(updated ?: throw NotFoundException())
                }
                delete("/{id}") {
                    val id = call.uuid("competitionId")
                    if (competitionService.isPassed(id)) return@delete call.respond(HttpStatusCode.Forbidden)
                    participantService.delete(id, call.uuid("id")) ?: throw NotFoundException()
                    call.respond(HttpStatusCode.NoContent)
                }
            }

            get("/teams") {
                val id = call.uuid("competitionId")
                competitionService.findById(id) ?: throw NotFoundException()
                val participants = participantService.findAllByCriteria(id, emptySet())
                call.respond(participants.map(ParticipantDto::team).toSet())
            }
        }
    }
}

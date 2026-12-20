package ru.pkozlov.brackets.competition.routing

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.plugins.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.koin.ktor.ext.inject
import ru.pkozlov.brackets.app.plugins.uuid
import ru.pkozlov.brackets.competition.service.CompetitionService

fun Application.competitionRoutes() {
    val service: CompetitionService by inject()
    routing {
        route("/competitions") {
            get("/upcoming") { call.respond(service.findUpcoming()) }
            get("/past") { call.respond(service.findPast()) }
            get("/{id}") {
                call.respond(service.findById(call.uuid("id")) ?: throw NotFoundException())
            }
            get("/{id}/categories") {
                call.respond(service.findById(call.uuid("id"))?.categories ?: throw NotFoundException())
            }
            authenticate("auth-session") {
                post {
                    call.respond(HttpStatusCode.Created, service.create(call.receive()))
                }
                put("/{id}") {
                    call.respond(service.update(call.uuid("id"), call.receive()) ?: throw NotFoundException())
                }
                post("/{id}/start") {
                    call.respond(service.startCompetition(call.uuid("id")) ?: throw NotFoundException())
                }
                post("/{id}/complete") {
                    call.respond(service.completeCompetition(call.uuid("id")) ?: throw NotFoundException())
                }
            }
        }
    }
}

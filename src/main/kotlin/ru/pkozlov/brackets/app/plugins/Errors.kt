package ru.pkozlov.brackets.app.plugins

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import ru.pkozlov.brackets.app.exception.InvalidInputException
import ru.pkozlov.brackets.app.exception.StateConflictException

fun Application.configureErrors() {
    install(StatusPages) {
        exception<StateConflictException> { call, error ->
            call.respond(HttpStatusCode.Conflict, error.message.orEmpty())
        }
        exception<InvalidInputException> { call, error ->
            call.respond(HttpStatusCode.UnprocessableEntity, error.message.orEmpty())
        }
    }
}

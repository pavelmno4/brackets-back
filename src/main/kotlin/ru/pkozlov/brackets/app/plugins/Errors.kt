package ru.pkozlov.brackets.app.plugins

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.plugins.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import java.util.UUID
import kotlinx.serialization.Serializable
import ru.pkozlov.brackets.app.exception.InvalidInputException
import ru.pkozlov.brackets.app.exception.ResourceNotFoundException
import ru.pkozlov.brackets.app.exception.StateConflictException

@Serializable
data class ApiError(val status: Int, val message: String)

fun ApplicationCall.uuid(name: String): UUID {
    val raw = parameters[name] ?: throw BadRequestException("Missing $name")
    return try {
        UUID.fromString(raw).also {
            if (!it.toString().equals(raw, ignoreCase = true)) throw BadRequestException("Invalid $name")
        }
    } catch (e: IllegalArgumentException) {
        throw BadRequestException("Invalid $name", e)
    }
}

private suspend fun ApplicationCall.respondError(status: HttpStatusCode, message: String = status.description) =
    respond(status, ApiError(status.value, message))

fun Application.configureErrors() {
    install(StatusPages) {
        exception<StateConflictException> { call, error ->
            call.respondError(HttpStatusCode.Conflict, error.message.orEmpty())
        }
        exception<InvalidInputException> { call, error ->
            call.respondError(HttpStatusCode.UnprocessableEntity, error.message.orEmpty())
        }
        exception<BadRequestException> { call, _ -> call.respondError(HttpStatusCode.BadRequest) }
        exception<ResourceNotFoundException> { call, _ -> call.respondError(HttpStatusCode.NotFound) }
        exception<NotFoundException> { call, _ -> call.respondError(HttpStatusCode.NotFound) }
        status(HttpStatusCode.BadRequest, HttpStatusCode.Unauthorized, HttpStatusCode.Forbidden,
            HttpStatusCode.NotFound, HttpStatusCode.MethodNotAllowed, HttpStatusCode.UnsupportedMediaType) { call, code ->
            call.respondError(code)
        }
    }
}

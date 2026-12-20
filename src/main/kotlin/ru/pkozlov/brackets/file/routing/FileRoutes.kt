package ru.pkozlov.brackets.file.routing

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.plugins.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.koin.ktor.ext.inject
import ru.pkozlov.brackets.app.dto.AgeCategory
import ru.pkozlov.brackets.app.dto.WeightCategory
import ru.pkozlov.brackets.app.enumeration.Gender
import ru.pkozlov.brackets.app.plugins.uuid
import ru.pkozlov.brackets.file.service.FileService

fun Application.fileRoutes() {
    val fileService: FileService by inject()

    routing {
        route("/competitions/{competitionId}/files") {

            authenticate("auth-session") {
                get("/grids") {
                    val competitionId = call.uuid("competitionId")
                    val gender = call.request.queryParameters["gender"]?.let { value ->
                        Gender.entries.find { it.name == value } ?: throw BadRequestException("Invalid gender")
                    }
                    val ageCategory = call.request.queryParameters["ageCategory"]?.run(::AgeCategory)
                    val weightCategory = call.request.queryParameters["weightCategory"]?.run(::WeightCategory)

                    fileService.getGridsContentInPdf(competitionId, gender, ageCategory, weightCategory)
                        ?: throw NotFoundException()
                    call.respond(HttpStatusCode.OK, "Grid files generated")
                }
            }
        }
    }
}

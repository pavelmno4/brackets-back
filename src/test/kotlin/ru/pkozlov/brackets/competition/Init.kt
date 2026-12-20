package ru.pkozlov.brackets.competition

import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.config.*
import io.ktor.server.testing.*
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.jdbc.*
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.koin.dsl.module
import org.koin.ktor.plugin.Koin
import ru.pkozlov.brackets.app.plugins.configureErrors
import ru.pkozlov.brackets.app.plugins.configureSerialization
import ru.pkozlov.brackets.competition.di.competitionModule
import ru.pkozlov.brackets.competition.domain.*
import ru.pkozlov.brackets.competition.dto.category.CategoriesByGender
import ru.pkozlov.brackets.competition.enumeration.Stage
import ru.pkozlov.brackets.competition.routing.competitionRoutes
import ru.pkozlov.brackets.grid.di.gridModule
import ru.pkozlov.brackets.grid.domain.GridTable
import ru.pkozlov.brackets.grid.routing.gridRoutes
import ru.pkozlov.brackets.participant.di.participantModule
import ru.pkozlov.brackets.participant.routing.participantRoutes
import java.time.LocalDateTime
import java.util.UUID

// Exposed worker threads share the same database. Reset its schema before each test.
private val testDatabase by lazy {
    Database.connect("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
}

private val now = LocalDateTime.parse("2024-09-15T12:15:00")

fun ApplicationTestBuilder.initPlugins() {
    environment { config = MapApplicationConfig() }
    application {
        transaction(testDatabase) {
            exec("DROP ALL OBJECTS")
            SchemaUtils.create(CompetitionTable, GridTable)
            listOf(17, 5, 24).forEachIndexed { index, day ->
                Competition.new(UUID.fromString("eff81db2-e3f5-47eb-bdd8-827ed5dfb32${index + 2}")) {
                    title = "Турнир номер ${index + 1}"
                    startDate = now.toLocalDate().withDayOfMonth(day)
                    endDate = startDate
                    address = "Москва"
                    imagePath = "/image"
                    categories = CategoriesByGender(emptyList(), emptyList())
                    deleted = index == 2
                    stage = Stage.REGISTRATION
                    createdAt = now
                    updatedAt = now
                }
            }
        }
        install(Koin) {
            modules(competitionModule, participantModule, gridModule, module {
                single<() -> LocalDateTime> { { now } }
            })
        }
        install(Authentication) {
            provider("auth-session") {
                authenticate { it.principal(UserIdPrincipal("test")) }
            }
        }
        configureSerialization()
        configureErrors()
        competitionRoutes()
        gridRoutes()
        participantRoutes()
    }
}

fun ApplicationTestBuilder.initClient() = createClient {
    install(ContentNegotiation) { json() }
}

package ru.pkozlov.brackets.app.plugins

import io.ktor.server.application.*
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.migration.jdbc.MigrationUtils
import org.koin.ktor.ext.inject
import ru.pkozlov.brackets.app.config.DatabaseConfig
import ru.pkozlov.brackets.app.exception.SchemaValidationException
import ru.pkozlov.brackets.auth.domain.UserTable
import ru.pkozlov.brackets.competition.domain.CompetitionTable
import ru.pkozlov.brackets.grid.domain.GridTable
import ru.pkozlov.brackets.participant.domain.ParticipantTable
import ru.pkozlov.brackets.participant.domain.TeamTable

fun Application.configureDatabaseMigration() {
    val config: DatabaseConfig by inject<DatabaseConfig>()

    Flyway
        .configure()
        .dataSource(config.jdbcUrl, config.username, config.password)
        .load()
        .migrate()

    transaction {
        MigrationUtils.statementsRequiredForDatabaseMigration(
            CompetitionTable,
            ParticipantTable,
            TeamTable,
            UserTable,
            GridTable
        )
            .takeIf { it.isNotEmpty() }
            ?.let { statements ->
                throw SchemaValidationException("Tables and entity objects are mismatch. Execute statements:\n${statements.joinToString(separator = "\n")}")
            }
    }
}
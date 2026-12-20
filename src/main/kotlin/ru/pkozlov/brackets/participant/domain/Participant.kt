package ru.pkozlov.brackets.participant.domain

import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.dao.id.java.UUIDTable
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.dao.java.UUIDEntity
import org.jetbrains.exposed.v1.dao.java.UUIDEntityClass
import org.jetbrains.exposed.v1.javatime.date
import ru.pkozlov.brackets.app.dto.AgeCategory
import ru.pkozlov.brackets.app.dto.WeightCategory
import ru.pkozlov.brackets.app.enumeration.Gender
import ru.pkozlov.brackets.competition.domain.CompetitionTable
import java.math.BigDecimal
import java.time.LocalDate
import java.util.*

object ParticipantTable : UUIDTable("participant") {
    val firstName: Column<String> = varchar("first_name", 255)
    val lastName: Column<String> = varchar("last_name", 255)
    val middleName: Column<String> = varchar("middle_name", 255)
    val birthDate: Column<LocalDate> = date("birth_date")
    val gender: Column<Gender> = enumerationByName<Gender>("gender", 6)
        .index("participant_gender_idx")
    val ageCategory: Column<AgeCategory> = varchar("age_category", 255)
        .transform({ AgeCategory(it) }, { it.value })
        .index("participant_age_category_idx")
    val weightCategory: Column<WeightCategory> = varchar("weight_category", 255)
        .transform({ WeightCategory(it) }, { it.value })
        .index("participant_weight_category_idx")
    val weight: Column<BigDecimal?> = decimal("weight", 5, 2).nullable()
    val rank: Column<String?> = varchar("rank", 255).nullable()
    val settlement: Column<String?> = varchar("settlement", 255).nullable()
    val coachFullName: Column<String?> = varchar("coach_full_name", 255).nullable()
    val teamId: Column<EntityID<UUID>> = reference(
        name = "team_id",
        foreign = TeamTable,
        fkName = "participant_team_id_fk"
    )
        .index("participant_team_id_idx")
    val competitionId: Column<UUID> = javaUUID("competition_id")
        .references(
            ref = CompetitionTable.id,
            fkName = "participant_competition_id_fk"
        )
        .index("participant_competition_id_idx")
}

class Participant(id: EntityID<UUID>) : UUIDEntity(id) {
    companion object : UUIDEntityClass<Participant>(ParticipantTable)

    var firstName: String by ParticipantTable.firstName
    var lastName: String by ParticipantTable.lastName
    var middleName: String by ParticipantTable.middleName
    var birthDate: LocalDate by ParticipantTable.birthDate
    var gender: Gender by ParticipantTable.gender
    var ageCategory: AgeCategory by ParticipantTable.ageCategory
    var weightCategory: WeightCategory by ParticipantTable.weightCategory
    var weight: BigDecimal? by ParticipantTable.weight
    var rank: String? by ParticipantTable.rank
    var settlement: String? by ParticipantTable.settlement
    var coachFullName: String? by ParticipantTable.coachFullName
    var team: Team by Team referencedOn ParticipantTable.teamId
    var competitionId: UUID by ParticipantTable.competitionId
}
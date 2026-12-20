package ru.pkozlov.brackets.participant.domain

import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.dao.id.java.UUIDTable
import org.jetbrains.exposed.v1.dao.java.UUIDEntity
import org.jetbrains.exposed.v1.dao.java.UUIDEntityClass
import java.util.*

object TeamTable : UUIDTable("team") {
    val name: Column<String> = varchar("name", 255).uniqueIndex("team_name_idx")
}

class Team(id: EntityID<UUID>) : UUIDEntity(id) {
    companion object : UUIDEntityClass<Team>(TeamTable)

    var name: String by TeamTable.name
}
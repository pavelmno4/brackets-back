package ru.pkozlov.brackets.grid.service

import java.util.*
import ru.pkozlov.brackets.app.dto.AgeCategory
import ru.pkozlov.brackets.app.dto.WeightCategory
import ru.pkozlov.brackets.app.enumeration.Gender
import ru.pkozlov.brackets.app.exception.InvalidInputException
import ru.pkozlov.brackets.app.exception.ResourceNotFoundException
import ru.pkozlov.brackets.app.utils.suspendTransaction
import ru.pkozlov.brackets.competition.repository.CompetitionRepository
import ru.pkozlov.brackets.grid.domain.Grid
import ru.pkozlov.brackets.grid.dto.*
import ru.pkozlov.brackets.grid.mapper.asDto
import ru.pkozlov.brackets.grid.repository.GridRepository
import ru.pkozlov.brackets.participant.dto.criteria.Criteria
import ru.pkozlov.brackets.participant.mapper.asDto
import ru.pkozlov.brackets.participant.repository.ParticipantRepository

class GridService(
    private val gridRepository: GridRepository,
    private val participantRepository: ParticipantRepository,
    private val competitionRepository: CompetitionRepository
) {
    suspend fun generateByCriteria(
        competitionId: UUID,
        criteria: Set<Criteria<*>>
    ): List<GridDto> = suspendTransaction {
        competitionRepository.lockById(competitionId) ?: throw ResourceNotFoundException()
        val categories = participantRepository.findAllByCriteria(competitionId, criteria)
            .filter { it.weight != null }
            .map { it.asDto() }
            .groupBy { Triple(it.gender, it.ageCategory, it.weightCategory) }
            .mapValues { (_, participants) -> DendrogramComponent.createAndFill(participants) }

        if (categories.isEmpty()) throw InvalidInputException("No weighed participants in selected categories")

        gridRepository.deleteByCriteria(competitionId, criteria)
        participantRepository.deleteAllByCriteriaAndWeightNull(competitionId, criteria)
        categories.map { (category, nodes) ->
            gridRepository.create {
                this.competitionId = competitionId
                gender = category.first
                ageCategory = category.second
                weightCategory = category.third
                dendrogram = nodes
                show = false
            }.asDto()
        }
    }

    suspend fun patchGridsVisibility(
        competitionId: UUID,
        gender: Gender,
        ageCategory: AgeCategory,
        weightCategory: WeightCategory?,
        show: Boolean
    ): List<GridDto> = suspendTransaction {
        gridRepository
            .findBy(
                competitionId = competitionId,
                gender = gender,
                ageCategory = ageCategory,
                weightCategory = weightCategory
            )
            .onEach { grid -> grid.show = show }
            .map(Grid::asDto)
    }

    suspend fun setWinnerForNode(competitionId: UUID, gridId: UUID, nodeId: UUID, winnerNodeId: UUID): GridDto? = suspendTransaction {
        gridRepository.update(gridId) { grid ->
            if (grid.competitionId != competitionId) throw ResourceNotFoundException()
            grid.replaceResults(grid.dendrogram.selectWinner(nodeId, winnerNodeId))
        }?.asDto()
    }

    private fun Grid.replaceResults(nodes: List<Node>) {
        if (nodes == dendrogram) return
        dendrogram = nodes
        firstPlaceParticipantId = null
        secondPlaceParticipantId = null
        thirdPlaceParticipantId = null
    }

    suspend fun patchMedalists(competitionId: UUID, gridId: UUID, patchMedalists: PatchGridMedalistsDto): GridDto? = suspendTransaction {
        gridRepository.update(gridId) { grid ->
            if (grid.competitionId != competitionId) throw ResourceNotFoundException()
            grid.dendrogram.validateMedalists(listOfNotNull(
                patchMedalists.firstPlaceParticipantId,
                patchMedalists.secondPlaceParticipantId,
                patchMedalists.thirdPlaceParticipantId
            ))
            grid.firstPlaceParticipantId = patchMedalists.firstPlaceParticipantId
            grid.secondPlaceParticipantId = patchMedalists.secondPlaceParticipantId
            grid.thirdPlaceParticipantId = patchMedalists.thirdPlaceParticipantId
        }?.asDto()
    }

    suspend fun swapNodes(competitionId: UUID, gridId: UUID, swapNodes: PatchGridSwapNodesDto): GridDto? = suspendTransaction {
        gridRepository.update(gridId) { grid ->
            if (grid.competitionId != competitionId) throw ResourceNotFoundException()
            grid.replaceResults(grid.dendrogram.swap(swapNodes.firstNodeId, swapNodes.secondNodeId))
        }?.asDto()
    }

    suspend fun findBy(
        competitionId: UUID,
        gender: Gender?,
        ageCategory: AgeCategory?,
        weightCategory: WeightCategory?
    ): List<GridDto> = suspendTransaction {
        gridRepository.findBy(
            competitionId = competitionId,
            gender = gender,
            ageCategory = ageCategory,
            weightCategory = weightCategory
        ).map(Grid::asDto)
    }
}

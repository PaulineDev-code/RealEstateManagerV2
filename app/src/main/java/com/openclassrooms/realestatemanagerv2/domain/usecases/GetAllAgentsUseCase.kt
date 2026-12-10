package com.openclassrooms.realestatemanagerv2.domain.usecases

import com.openclassrooms.realestatemanagerv2.domain.model.Agent
import com.openclassrooms.realestatemanagerv2.domain.repositories.AgentRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * Use case responsible for observing the complete list of real estate agents.
 *
 * This is primarily used to populate selection components (Spinners/Dropdowns)
 * in property creation, edition, and search filter screens.
 */
interface GetAllAgentsUseCase {

    /**
     * Executes the observation of all registered agents.
     *
     * @return A [Flow] emitting the list of [Agent] domain models.
     */
    operator fun invoke(): Flow<List<Agent>>
}

/**
 * Standard implementation of [GetAllAgentsUseCase].
 *
 * It delegates the data fetching to the [AgentRepository], which handles
 * communication with the underlying data source.
 *
 * @property agentRepository The repository used to access agent data.
 */
class GetAllAgentsUseCaseImpl @Inject constructor(
    private val agentRepository: AgentRepository
) : GetAllAgentsUseCase {
    override operator fun invoke(): Flow<List<Agent>> = agentRepository.getAllAgents()
}

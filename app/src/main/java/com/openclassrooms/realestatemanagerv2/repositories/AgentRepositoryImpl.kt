package com.openclassrooms.realestatemanagerv2.repositories

import com.openclassrooms.realestatemanagerv2.data.dao.AgentDAO
import com.openclassrooms.realestatemanagerv2.domain.model.Agent
import com.openclassrooms.realestatemanagerv2.domain.repositories.AgentRepository
import com.openclassrooms.realestatemanagerv2.utils.toAgentEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AgentRepositoryImpl @Inject constructor(
    private val agentDao: AgentDAO
) : AgentRepository {

    override suspend fun insertAgent(agent: Agent): Unit {
        val agentEntity = agent.toAgentEntity()
        agentDao.insertAgent(agentEntity)
    }

    override suspend fun updateAgent(agent: Agent): Unit {
        val agentEntity = agent.toAgentEntity()
        agentDao.updateAgent(agentEntity)
    }

    override fun getAllAgents(): Flow<List<Agent>> =
        agentDao.getAllAgents()
            .map { agentEntities ->
                agentEntities.map { agentEntity ->
                    Agent.fromAgentEntity(agentEntity)
                }
            }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
}
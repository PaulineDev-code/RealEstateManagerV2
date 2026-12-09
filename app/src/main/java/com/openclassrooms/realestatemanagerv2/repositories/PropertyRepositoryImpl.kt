package com.openclassrooms.realestatemanagerv2.repositories

import androidx.room.withTransaction
import com.openclassrooms.realestatemanagerv2.data.dao.AgentDAO
import com.openclassrooms.realestatemanagerv2.data.dao.MediaDAO
import com.openclassrooms.realestatemanagerv2.data.dao.PointOfInterestCrossRefDAO
import com.openclassrooms.realestatemanagerv2.data.dao.PropertyLocalDAO
import com.openclassrooms.realestatemanagerv2.data.database.MyDatabase
import com.openclassrooms.realestatemanagerv2.domain.model.Property
import com.openclassrooms.realestatemanagerv2.domain.model.PropertySearchCriteria
import com.openclassrooms.realestatemanagerv2.domain.repositories.PropertyRepository
import com.openclassrooms.realestatemanagerv2.utils.mapToMediaEntities
import com.openclassrooms.realestatemanagerv2.utils.mapToPointOfInterestCrossRefs
import com.openclassrooms.realestatemanagerv2.utils.toAgentEntity
import com.openclassrooms.realestatemanagerv2.utils.toPropertyLocalEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PropertyRepositoryImpl @Inject constructor(private val database: MyDatabase,
                                             private val propertyDao : PropertyLocalDAO,
                                             private val agentDao: AgentDAO,
                                             private val mediaDao: MediaDAO,
                                             private val pointOfInterestCrossRefDao: PointOfInterestCrossRefDAO
) : PropertyRepository {

    override suspend fun insertProperty(property: Property ) {
        val propertyEntity = property.toPropertyLocalEntity()
        val agentEntity = property.agent.toAgentEntity()
        val photosEntities = property.mapToMediaEntities()
        val pointsOfInterestCrossRefs = property.mapToPointOfInterestCrossRefs()

        database.withTransaction {

            agentDao.insertAgent(agentEntity)
            propertyDao.insertProperty(propertyEntity)
            mediaDao.insertMedias(photosEntities)
            pointOfInterestCrossRefDao.insertAll(pointsOfInterestCrossRefs)
        }
    }

    override suspend fun updateProperty(property: Property) {
        val propertyEntity = property.toPropertyLocalEntity()
        val agentEntity = property.agent.toAgentEntity()
        val photosEntities = property.mapToMediaEntities()
        val pointsOfInterestCrossRefs = property.mapToPointOfInterestCrossRefs()

        database.withTransaction {
            agentDao.updateAgent(agentEntity)
            propertyDao.updateProperty(propertyEntity)
            // Medias : delete-then-reinsert
            mediaDao.deleteByPropertyId(propertyEntity.id)
            mediaDao.insertMedias(photosEntities)
            // Cross-refs : delete-then-reinsert
            pointOfInterestCrossRefDao.deleteByPropertyId(propertyEntity.id)
            pointOfInterestCrossRefDao.insertAll(pointsOfInterestCrossRefs)
        }
    }

    // Room re-emits on every write to any table joined by @Relation (medias, agents, POIs...),
    // distinctUntilChanged drops emissions whose mapped domain models did not change.
    // Mapping and comparison run on Dispatchers.Default, whatever the collector's dispatcher.
    override fun getAllProperties(): Flow<List<Property>> =
        propertyDao.getAllProperties()
            .map { propertyEntities ->
                propertyEntities.map { propertyWithDetails ->
                    Property.fromPropertyWithDetails(propertyWithDetails)
                }
            }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)

    override fun getPropertyById(id: String): Flow<Property?> =
        propertyDao.getPropertyById(id)
            .map { propertyWithDetails ->
                propertyWithDetails?.let { Property.fromPropertyWithDetails(it) }
            }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)

    override fun getPropertyTypes(): Flow<List<String>> =
        propertyDao.getDistinctTypes().distinctUntilChanged()

    override fun searchByCriteria(
        criteria: PropertySearchCriteria
    ): Flow<List<Property>> =
        propertyDao.searchByCriteria(
            propertyTypes       = criteria.propertyType
                ?.takeIf { it.isNotEmpty() },
            propertyTypesCount = criteria.propertyType?.size,
            minPrice            = criteria.minPrice,
            maxPrice            = criteria.maxPrice,
            minArea             = criteria.minArea,
            maxArea             = criteria.maxArea,
            minRooms            = criteria.minNumberOfRooms,
            maxRooms            = criteria.maxNumberOfRooms,
            minPhotos           = criteria.minPhotos,
            minVideos           = criteria.minVideos,
            pointOfInterestIds  = criteria.nearbyPointsOfInterest
                ?.map { it.serialName }
                ?.takeIf { it.isNotEmpty() },
            pointOfInterestCount= criteria.nearbyPointsOfInterest?.size,
            minEntryDate        = criteria.minEntryDate,
            minSaleDate         = criteria.minSaleDate,
            agentId             = criteria.agentId
        )
            .map { propertyEntities ->
                propertyEntities.map { propertyWithDetails ->
                    Property.fromPropertyWithDetails(propertyWithDetails)
                }
            }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)

}
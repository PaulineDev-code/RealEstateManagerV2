package com.openclassrooms.realestatemanagerv2.domain.usecases

import com.openclassrooms.realestatemanagerv2.domain.model.Property
import com.openclassrooms.realestatemanagerv2.domain.repositories.PropertyRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * Use case responsible for observing the complete collection of real estate properties.
 *
 * This component acts as the primary data fetcher for the property list screens,
 * abstracting the [PropertyRepository] and providing the Domain layer with
 * the full dataset from the local storage.
 */
interface GetAllPropertiesUseCase {

    /**
     * Executes the observation of all properties.
     *
     * @return A [Flow] emitting the list of all [Property] domain models available in the system.
     */
    operator fun invoke(): Flow<List<Property>>
}

/**
 * Standard implementation of [GetAllPropertiesUseCase].
 *
 * It communicates with the [PropertyRepository] to fetch the data.
 * The execution context is typically managed by the repository or the caller
 * to ensure thread safety and non-blocking UI.
 *
 * @property propertyRepository The repository used as the single source of truth for property data.
 */
class GetAllPropertiesUseCaseImpl @Inject constructor(
    private val propertyRepository: PropertyRepository
) : GetAllPropertiesUseCase {

    override operator fun invoke(): Flow<List<Property>> =
        propertyRepository.getAllProperties()
}
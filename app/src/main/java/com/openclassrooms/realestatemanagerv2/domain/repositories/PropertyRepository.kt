package com.openclassrooms.realestatemanagerv2.domain.repositories

import com.openclassrooms.realestatemanagerv2.domain.model.Property
import com.openclassrooms.realestatemanagerv2.domain.model.PropertySearchCriteria
import kotlinx.coroutines.flow.Flow

/**
 * Repository interface that defines the data contract for all [Property] operations.
 *
 * This interface acts as the Single Source of Truth for the application's real estate data.
 * It abstracts the underlying storage mechanism (e.g., Room database) from the domain layer,
 * ensuring that business logic remains independent of data persistence details.
 */
interface PropertyRepository {

    /**
     * Persists a new property into the data source.
     *
     * @param property The [Property] domain model to be inserted.
     */
    suspend fun insertProperty(property: Property): Unit

    /**
     * Updates an existing property's information in the data source.
     *
     * @param property The [Property] domain model containing updated values.
     */
    suspend fun updateProperty(property: Property): Unit

    /**
     * Observes the complete list of all properties stored in the database.
     *
     * @return A [Flow] emitting the list of all available [Property] objects
     * each time one of the underlying tables changes.
     */
    fun getAllProperties(): Flow<List<Property>>

    /**
     * Observes a specific property by its unique identifier.
     *
     * @param id The unique ID of the property to find.
     * @return A [Flow] emitting the [Property] matching the ID,
     * or null if no property exists with this ID.
     */
    fun getPropertyById(id: String): Flow<Property?>

    /**
     * Observes the list of all distinct property types currently available
     * in the data source (e.g., House, Apartment, Loft).
     *
     * This is primarily used to populate the property type filter in search or creation forms.
     *
     * @return A [Flow] emitting the list of unique property type strings.
     */
    fun getPropertyTypes(): Flow<List<String>>

    /**
     * Performs a complex search query based on multiple filtering criteria.
     *
     * @param criteria An object containing the various filter parameters
     * (price range, area, rooms, etc.).
     * @return A [Flow] emitting the filtered list of [Property] objects matching
     * the specified [PropertySearchCriteria], updated when the data changes.
     */
    fun searchByCriteria(criteria: PropertySearchCriteria): Flow<List<Property>>
}
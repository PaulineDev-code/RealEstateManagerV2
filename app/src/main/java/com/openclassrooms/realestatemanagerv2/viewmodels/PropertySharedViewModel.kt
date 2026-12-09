package com.openclassrooms.realestatemanagerv2.viewmodels

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.openclassrooms.realestatemanagerv2.domain.model.PropertySearchCriteria
import com.openclassrooms.realestatemanagerv2.domain.usecases.GetAllPropertiesUseCase
import com.openclassrooms.realestatemanagerv2.domain.usecases.ObserveNetworkStatusUseCase
import com.openclassrooms.realestatemanagerv2.domain.usecases.SearchPropertiesUseCase
import com.openclassrooms.realestatemanagerv2.domain.usecases.UpdateMissingLocationUseCase
import com.openclassrooms.realestatemanagerv2.ui.states.PropertyUiState
import com.openclassrooms.realestatemanagerv2.ui.states.SavedPropertyChange
import com.openclassrooms.realestatemanagerv2.utils.DatabaseStatusTracker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Shared ViewModel responsible for orchestrating the property list state, search filtering,
 * and real-time synchronization across the application.
 *
 * This ViewModel serves as a central hub for:
 * 1. **Data Orchestration**: Observing the property list from the database (full list or
 *    search results) and combining it with real-time network status monitoring via
 *    [ObserveNetworkStatusUseCase]. Any database change is reflected without manual refresh.
 * 2. **Adaptive Layout Management**: Controls `detailPaneCloseVersion` to synchronize
 *    the visibility of the detail panel during major state transitions (e.g., new search).
 * 3. **Smart Data Loading**: Ensuring the database is fully initialized via [DatabaseStatusTracker]
 *    before any queries are executed.
 * 4. **Geocoding Maintenance**: Automatically triggering [UpdateMissingLocationUseCase]
 *    on startup and each time the network comes back, to resolve coordinates for
 *    properties added offline.
 * 5. **Out-of-filters warning**: when a property is added or edited while a search is active
 *    and it does not match the criteria, its detail stays displayed and the filtered list is
 *    kept as is; `outOfFiltersWarning` tells the UI which warning to show until acknowledged.
 *
 * @property getAllPropertiesUseCase Use case to observe the complete list of properties.
 * @property searchPropertiesUseCase Use case for multi-criteria property filtering.
 * @property updateMissingLocationUseCase Use case to geocode addresses that lack coordinates.
 * @property observeNetworkStatusUseCase Use case to provide a real-time stream of connectivity status.
 * @property databaseStatusTracker Utility to ensure Room DB readiness before data collection.
 */

private const val TAG = "PropertySharedViewModel"

@HiltViewModel
class PropertySharedViewModel @Inject constructor
    (private val getAllPropertiesUseCase: GetAllPropertiesUseCase,
     private val searchPropertiesUseCase: SearchPropertiesUseCase,
     private val updateMissingLocationUseCase: UpdateMissingLocationUseCase,
     private val observeNetworkStatusUseCase: ObserveNetworkStatusUseCase,
     private val databaseStatusTracker: DatabaseStatusTracker
) : ViewModel() {

    /**
     * UI-only state, kept apart from the database stream so that a new emission
     * of the property list never resets it.
     */
    private data class ListUiLocalState(
        val addedPropertyId: String? = null,
        val detailPaneCloseVersion: Int = 0,
        val outOfFiltersWarning: SavedPropertyChange? = null
    )

    /**
     * What the list displays.
     *
     * @property criteria Active search criteria, or null to display the full list.
     * @property attempt Incremented to restart the database collection, which ends after an error.
     */
    private data class ListQuery(
        val criteria: PropertySearchCriteria? = null,
        val attempt: Int = 0
    )

    private val networkFlow = observeNetworkStatusUseCase()

    private val listQuery = MutableStateFlow(ListQuery())

    private val localState = MutableStateFlow(ListUiLocalState())

    /**
     * Property list observed from the database. Switches to the new query each time
     * the criteria change, and waits for the pre-population to avoid displaying an
     * empty list on first launch.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val propertiesFlow: Flow<PropertyUiState> =
        listQuery
            .flatMapLatest { (criteria, attempt) ->
                // The use case is called inside the flow so that catch also covers a failing call
                flow {
                    emitAll(
                        if (criteria != null) {
                            searchPropertiesUseCase(criteria)
                        } else {
                            getAllPropertiesUseCase()
                        }
                    )
                }
                    .map<_, PropertyUiState> { propertyList ->
                        Log.d(TAG, "Collected ${propertyList.size} properties")
                        PropertyUiState.Success(
                            properties = propertyList,
                            isFiltered = criteria != null
                        )
                    }
                    .catch { exception ->
                        Log.e(TAG, "Error collecting properties", exception)
                        emit(PropertyUiState.Error(exception.message ?: "Unknown error"))
                    }
            }
            .onStart { databaseStatusTracker.isReady.first { it } }

    /**
     * Exposes the unified UI state.
     * Uses [combine] to merge the database property list, the UI-only state and the
     * live network status flow.
     * Implements [stateIn] to share the state efficiently across multiple screens
     * while maintaining a 5-second buffer for configuration changes.
     */
    val uiState: StateFlow<PropertyUiState> = combine(
        propertiesFlow, localState, networkFlow
    ) { propertyUiState, local, networkStatus ->

        Log.d(TAG, "[Combine] Combining networkStatus: $networkStatus ")
        if (propertyUiState is PropertyUiState.Success) {
            propertyUiState.copy(
                networkStatus = networkStatus,
                addedPropertyId = local.addedPropertyId,
                detailPaneCloseVersion = local.detailPaneCloseVersion,
                outOfFiltersWarning = local.outOfFiltersWarning
            )
        } else propertyUiState
    }.catch { Log.e(TAG, "error combining flows", it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PropertyUiState.Loading)

    init {
        viewModelScope.launch {
            databaseStatusTracker.isReady.first { it }
            updateMissingLocations()
        }
    }

    /**
     * Signals the UI to display the detail of a property that was just added or edited
     * (or clears the signal with null).
     */
    fun updateAddedProperty(propertyId: String?) {
        localState.update { it.copy(addedPropertyId = propertyId) }
        Log.d(TAG, "succes added property ID: ${localState.value.addedPropertyId}")
    }

    /**
     * Called when returning from the Add or Edit screen: displays the saved property's detail.
     *
     * If a search is active and the property does not match its criteria, the property
     * will not appear in the filtered list: the out-of-filters warning matching [change] is raised.
     */
    fun onPropertySaved(propertyId: String, change: SavedPropertyChange) {
        updateAddedProperty(propertyId)
        // A warning left unacknowledged (the user navigated away) is about the previous save
        localState.update { it.copy(outOfFiltersWarning = null) }

        val criteria = listQuery.value.criteria
        if (criteria != null) {
            viewModelScope.launch {
                // Asks the database rather than the displayed list, which may not be refreshed yet
                val matchesCriteria = try {
                    searchPropertiesUseCase(criteria).first().any { it.id == propertyId }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: Exception) {
                    Log.e(TAG, "Error checking property against criteria", exception)
                    true
                }
                // Ignores the result if the filters changed while checking
                if (!matchesCriteria && listQuery.value.criteria == criteria) {
                    localState.update { it.copy(outOfFiltersWarning = change) }
                }
            }
        }
    }

    /** Called when the user acknowledges the out-of-filters warning. */
    fun dismissOutOfFiltersWarning() {
        localState.update { it.copy(outOfFiltersWarning = null) }
    }

    /**
     * Switches the list to the results of [searchCriterias] and signals the UI
     * to close the Detail Pane.
     */
    fun searchProperties(searchCriterias: PropertySearchCriteria) {
        listQuery.update { it.copy(criteria = searchCriterias) }
        onFiltersChanged()
    }

    /**
     * Switches back to the full list, restarts the collection if it ended on an error,
     * and signals the UI to close the Detail Pane.
     */
    fun resetProperties() {
        listQuery.update { ListQuery(criteria = null, attempt = it.attempt + 1) }
        onFiltersChanged()
    }

    /**
     * Resolves missing geographic coordinates. Updated coordinates are written to the
     * database, so the observed list (Map Markers, Static Map previews) refreshes by itself.
     */
    suspend fun updateMissingLocations() {
        updateMissingLocationUseCase()
    }

    /** Closes the Detail Pane and drops the warning, which only made sense for the old filters. */
    private fun onFiltersChanged() {
        localState.update {
            it.copy(
                detailPaneCloseVersion = it.detailPaneCloseVersion + 1,
                outOfFiltersWarning = null
            )
        }
    }
}

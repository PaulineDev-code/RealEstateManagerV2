package com.openclassrooms.realestatemanagerv2.viewmodels

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.openclassrooms.realestatemanagerv2.domain.model.Photo
import com.openclassrooms.realestatemanagerv2.domain.model.Property
import com.openclassrooms.realestatemanagerv2.domain.usecases.GetPropertyByIdUseCase
import com.openclassrooms.realestatemanagerv2.ui.states.PropertyDetailsUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel responsible for managing the details of a specific property.
 *
 * It observes the property data and maintains the state of the
 * photo viewer (selected index and visibility).
 *
 * @property getPropertyByIdUseCase Use case to retrieve a single property by its unique ID.
 */
@HiltViewModel
class PropertyDetailsViewModel @Inject constructor
    (private val getPropertyByIdUseCase: GetPropertyByIdUseCase) : ViewModel() {

    private val _uiState =
        MutableStateFlow<PropertyDetailsUiState>(PropertyDetailsUiState.Success(null))

    /**
     * Observable UI state representing the details of the property,
     * including loading and error states.
     */
    val uiState: StateFlow<PropertyDetailsUiState> = _uiState

    private var observedPropertyId: String? = null
    private var observeJob: Job? = null

    /**
     * Starts observing a property by its ID and updates the UI state on every database change.
     *
     * If the requested property is already being observed, the call is ignored: the state
     * is kept up to date by the running collection. After an error the collection ends,
     * so calling again with the same ID retries.
     *
     * @param id The unique identifier of the property to observe.
     */
    fun getPropertyById(id: String) {
        if (id == observedPropertyId && observeJob?.isActive == true) {
            return
        }
        observedPropertyId = id
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            _uiState.value = PropertyDetailsUiState.Loading
            flow { emitAll(getPropertyByIdUseCase(id)) }
                .catch { exception ->
                    Log.e("DetailsViewModel", "Error collecting property by id", exception)
                    _uiState.value = PropertyDetailsUiState.Error(
                        exception.message ?: "Unknown error"
                    )
                }
                .collect { property ->
                    Log.d("DetailsViewModel", "Collected property: ${property?.id}")
                    _uiState.update { currentState -> currentState.withProperty(property) }
                }
        }
    }

    /**
     * Applies a new emission of the observed property while keeping the photo viewer state,
     * so that a database change (e.g. an edit) does not close the viewer or reset its page.
     */
    private fun PropertyDetailsUiState.withProperty(property: Property?): PropertyDetailsUiState {
        val previous = this as? PropertyDetailsUiState.Success
            ?: return PropertyDetailsUiState.Success(property = property)
        // An edit can remove photos: keep the index within the new photo list,
        // and close the viewer if there is nothing left to show
        val photoCount = property?.media?.count { it is Photo } ?: 0
        return previous.copy(
            property = property,
            selectedPhotoIndex = previous.selectedPhotoIndex.coerceIn(0, (photoCount - 1).coerceAtLeast(0)),
            isPhotoViewerShown = previous.isPhotoViewerShown && photoCount > 0
        )
    }

    /**
     * Updates the index of the currently selected photo in the viewer.
     * @param newPhotoIndex The index of the photo to display.
     */
    fun updateSelectedPhotoIndex(newPhotoIndex: Int) {
        updateState {
            copy(selectedPhotoIndex = newPhotoIndex)
        }
    }

    /**
     * Toggles the visibility of the photo viewer overlay.
     * @param newIsPhotoViewerShown True to show the viewer, false to hide it.
     */
    fun updatePhotoViewerShown(newIsPhotoViewerShown: Boolean) {
        updateState {
            copy(isPhotoViewerShown = newIsPhotoViewerShown)
        }
    }

    /**
     * Atomically updates the [PropertyDetailsUiState.Success] state.
     * Ensures updates only occur when the UI is in a successful state.
     */
    private fun updateState(update: PropertyDetailsUiState.Success.() -> PropertyDetailsUiState.Success) {
        _uiState.update { currentState ->
            if (currentState is PropertyDetailsUiState.Success) {
                currentState.update()
            } else {
                currentState
            }
        }
    }
}
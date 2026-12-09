package com.openclassrooms.realestatemanagerv2.viewmodels

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import com.openclassrooms.realestatemanagerv2.domain.model.Agent
import com.openclassrooms.realestatemanagerv2.domain.model.NetworkStatus
import com.openclassrooms.realestatemanagerv2.domain.model.Property
import com.openclassrooms.realestatemanagerv2.domain.model.PropertySearchCriteria
import com.openclassrooms.realestatemanagerv2.domain.model.PropertyStatus
import com.openclassrooms.realestatemanagerv2.domain.usecases.GetAllPropertiesUseCase
import com.openclassrooms.realestatemanagerv2.domain.usecases.ObserveNetworkStatusUseCase
import com.openclassrooms.realestatemanagerv2.domain.usecases.SearchPropertiesUseCase
import com.openclassrooms.realestatemanagerv2.domain.usecases.UpdateMissingLocationUseCase
import com.openclassrooms.realestatemanagerv2.ui.states.PropertyUiState
import com.openclassrooms.realestatemanagerv2.ui.states.SavedPropertyChange
import com.openclassrooms.realestatemanagerv2.utils.DatabaseStatusTracker
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.any
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PropertySharedViewModelTest {

    @get:Rule
    val testDispatcher = object : TestWatcher() {
        override fun starting(description: Description) {
            Dispatchers.setMain(UnconfinedTestDispatcher())
        }
        override fun finished(description: Description) {
            Dispatchers.resetMain()
        }
    }

    private lateinit var getAllPropertiesUseCase: GetAllPropertiesUseCase
    private lateinit var searchPropertiesUseCase: SearchPropertiesUseCase
    private lateinit var updateMissingLocationUseCase: UpdateMissingLocationUseCase
    private lateinit var observeNetworkStatusUseCase: ObserveNetworkStatusUseCase
    private lateinit var databaseStatusTracker: DatabaseStatusTracker

    private val fakeAgent = Agent("agent-1", "John Doe", "555-0100", "john@example.com")

    private val fakeProperties = listOf(
        Property(
            id = "prop-1", type = "House", price = 300000.0, area = 120.0,
            numberOfRooms = 5, description = "Nice house", media = emptyList(),
            address = "123 Main St", latitude = 40.0, longitude = -74.0,
            nearbyPointsOfInterest = emptyList(), status = PropertyStatus.Available,
            entryDate = 1700000000000L, saleDate = null, agent = fakeAgent
        ),
        Property(
            id = "prop-2", type = "Apartment", price = 200000.0, area = 80.0,
            numberOfRooms = 3, description = "Modern flat", media = emptyList(),
            address = "456 Oak Ave", latitude = 41.0, longitude = -75.0,
            nearbyPointsOfInterest = emptyList(), status = PropertyStatus.Available,
            entryDate = 1700000000000L, saleDate = null, agent = fakeAgent
        )
    )

    private fun setupMocks(
        networkFlow: MutableStateFlow<NetworkStatus> = MutableStateFlow(NetworkStatus.Unknown),
        dbReady: Boolean = true
    ) {
        getAllPropertiesUseCase = mock()
        searchPropertiesUseCase = mock()
        updateMissingLocationUseCase = mock()
        observeNetworkStatusUseCase = mock()
        databaseStatusTracker = DatabaseStatusTracker()
        whenever(observeNetworkStatusUseCase()).thenReturn(networkFlow)
        if (dbReady) {
            databaseStatusTracker.notifyPrepopulated()
        }
    }

    private fun createViewModel(): PropertySharedViewModel {
        return PropertySharedViewModel(
            getAllPropertiesUseCase, searchPropertiesUseCase,
            updateMissingLocationUseCase, observeNetworkStatusUseCase,
            databaseStatusTracker
        )
    }

    /** Skips the initial [PropertyUiState.Loading] emitted by stateIn before the data arrives. */
    private suspend fun ReceiveTurbine<PropertyUiState>.awaitLoaded(): PropertyUiState {
        var state = awaitItem()
        while (state is PropertyUiState.Loading) state = awaitItem()
        return state
    }

    @Test
    fun init_dbReady_triggersLocationSync() = runTest {
        setupMocks()
        whenever(updateMissingLocationUseCase()).thenReturn(0)

        createViewModel()
        advanceUntilIdle()

        verify(updateMissingLocationUseCase).invoke()
    }

    @Test
    fun init_dbNotReady_waitsForReady() = runTest {
        setupMocks(dbReady = false)
        whenever(getAllPropertiesUseCase()).thenReturn(flowOf(fakeProperties))
        whenever(updateMissingLocationUseCase()).thenReturn(0)

        val viewModel = createViewModel()

        viewModel.uiState.test {
            assertEquals(PropertyUiState.Loading, awaitItem())
            verify(getAllPropertiesUseCase, never()).invoke()
            verify(updateMissingLocationUseCase, never()).invoke()

            databaseStatusTracker.notifyPrepopulated()

            val state = awaitLoaded() as PropertyUiState.Success
            assertEquals(fakeProperties, state.properties)
            cancelAndIgnoreRemainingEvents()
        }
        verify(updateMissingLocationUseCase).invoke()
    }

    @Test
    fun init_loadSuccess_emitsSuccessState() = runTest {
        setupMocks()
        whenever(getAllPropertiesUseCase()).thenReturn(flowOf(fakeProperties))
        whenever(updateMissingLocationUseCase()).thenReturn(0)

        val viewModel = createViewModel()

        viewModel.uiState.test {
            val state = awaitLoaded()
            assertTrue(state is PropertyUiState.Success)
            assertEquals(fakeProperties, (state as PropertyUiState.Success).properties)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun init_loadError_emitsErrorState() = runTest {
        setupMocks()
        whenever(getAllPropertiesUseCase()).thenReturn(flow { throw RuntimeException("DB error") })
        whenever(updateMissingLocationUseCase()).thenReturn(0)

        val viewModel = createViewModel()

        viewModel.uiState.test {
            val state = awaitLoaded()
            assertTrue(state is PropertyUiState.Error)
            assertEquals("DB error", (state as PropertyUiState.Error).message)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun uiState_combinesWithNetworkStatus_available() = runTest {
        val networkFlow = MutableStateFlow(NetworkStatus.Available)
        setupMocks(networkFlow = networkFlow)
        whenever(getAllPropertiesUseCase()).thenReturn(flowOf(fakeProperties))
        whenever(updateMissingLocationUseCase()).thenReturn(0)

        val viewModel = createViewModel()

        viewModel.uiState.test {
            val state = awaitLoaded()
            assertTrue(state is PropertyUiState.Success)
            assertEquals(NetworkStatus.Available, (state as PropertyUiState.Success).networkStatus)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun uiState_combinesWithNetworkStatus_unavailable() = runTest {
        val networkFlow = MutableStateFlow(NetworkStatus.Unavailable)
        setupMocks(networkFlow = networkFlow)
        whenever(getAllPropertiesUseCase()).thenReturn(flowOf(fakeProperties))
        whenever(updateMissingLocationUseCase()).thenReturn(0)

        val viewModel = createViewModel()

        viewModel.uiState.test {
            val state = awaitLoaded()
            assertTrue(state is PropertyUiState.Success)
            assertEquals(NetworkStatus.Unavailable, (state as PropertyUiState.Success).networkStatus)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun databaseEmission_updatesListWithoutReloading() = runTest {
        setupMocks()
        val databaseFlow = MutableStateFlow(fakeProperties)
        whenever(getAllPropertiesUseCase()).thenReturn(databaseFlow)
        whenever(updateMissingLocationUseCase()).thenReturn(0)

        val viewModel = createViewModel()

        viewModel.uiState.test {
            awaitLoaded()

            databaseFlow.value = listOf(fakeProperties[0])

            val state = awaitItem() as PropertyUiState.Success
            assertEquals(listOf(fakeProperties[0]), state.properties)
            cancelAndIgnoreRemainingEvents()
        }
        verify(getAllPropertiesUseCase, times(1)).invoke()
    }

    @Test
    fun databaseEmission_keepsUiLocalState() = runTest {
        setupMocks()
        val databaseFlow = MutableStateFlow(fakeProperties)
        whenever(getAllPropertiesUseCase()).thenReturn(databaseFlow)
        whenever(updateMissingLocationUseCase()).thenReturn(0)

        val viewModel = createViewModel()

        viewModel.uiState.test {
            awaitLoaded()
            viewModel.updateAddedProperty("new-prop")

            databaseFlow.value = listOf(fakeProperties[1])

            val state = expectMostRecentItem() as PropertyUiState.Success
            assertEquals(listOf(fakeProperties[1]), state.properties)
            assertEquals("new-prop", state.addedPropertyId)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun updateAddedProperty_updatesAddedId() = runTest {
        setupMocks()
        whenever(getAllPropertiesUseCase()).thenReturn(flowOf(fakeProperties))
        whenever(updateMissingLocationUseCase()).thenReturn(0)

        val viewModel = createViewModel()

        viewModel.uiState.test {
            awaitLoaded()
            viewModel.updateAddedProperty("new-prop")
            assertEquals("new-prop", (awaitItem() as PropertyUiState.Success).addedPropertyId)

            viewModel.updateAddedProperty(null)
            assertNull((awaitItem() as PropertyUiState.Success).addedPropertyId)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun searchProperties_emitsFilteredSuccess() = runTest {
        setupMocks()
        whenever(getAllPropertiesUseCase()).thenReturn(flowOf(fakeProperties))
        whenever(updateMissingLocationUseCase()).thenReturn(0)
        val criteria = PropertySearchCriteria(minPrice = 250000.0)
        val filtered = listOf(fakeProperties[0])
        whenever(searchPropertiesUseCase(criteria)).thenReturn(flowOf(filtered))

        val viewModel = createViewModel()

        viewModel.uiState.test {
            awaitLoaded()
            viewModel.searchProperties(criteria)

            val state = expectMostRecentItem()
            assertTrue(state is PropertyUiState.Success)
            state as PropertyUiState.Success
            assertTrue(state.isFiltered)
            assertEquals(filtered, state.properties)
            assertEquals(1, state.detailPaneCloseVersion)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun resetProperties_clearsFilterAndReloads() = runTest {
        setupMocks()
        whenever(getAllPropertiesUseCase()).thenReturn(flowOf(fakeProperties))
        whenever(updateMissingLocationUseCase()).thenReturn(0)
        val criteria = PropertySearchCriteria(minPrice = 250000.0)
        whenever(searchPropertiesUseCase(criteria)).thenReturn(flowOf(listOf(fakeProperties[0])))

        val viewModel = createViewModel()

        viewModel.uiState.test {
            awaitLoaded()
            viewModel.searchProperties(criteria)
            viewModel.resetProperties()

            val state = expectMostRecentItem()
            assertTrue(state is PropertyUiState.Success)
            state as PropertyUiState.Success
            assertFalse(state.isFiltered)
            assertEquals(fakeProperties, state.properties)
            assertEquals(2, state.detailPaneCloseVersion)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun resetProperties_afterError_restartsCollection() = runTest {
        setupMocks()
        whenever(getAllPropertiesUseCase()).thenReturn(
            flow { throw RuntimeException("DB error") },
            flowOf(fakeProperties)
        )
        whenever(updateMissingLocationUseCase()).thenReturn(0)

        val viewModel = createViewModel()

        viewModel.uiState.test {
            assertTrue(awaitLoaded() is PropertyUiState.Error)

            viewModel.resetProperties()

            val state = expectMostRecentItem()
            assertTrue(state is PropertyUiState.Success)
            assertEquals(fakeProperties, (state as PropertyUiState.Success).properties)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun updateMissingLocations_doesNotReloadList() = runTest {
        setupMocks()
        whenever(getAllPropertiesUseCase()).thenReturn(flowOf(fakeProperties))
        whenever(updateMissingLocationUseCase()).thenReturn(2)

        val viewModel = createViewModel()

        viewModel.uiState.test {
            awaitLoaded()
            viewModel.updateMissingLocations()
            cancelAndIgnoreRemainingEvents()
        }
        // init + explicit call; the list itself is refreshed by the database Flow
        verify(updateMissingLocationUseCase, times(2)).invoke()
        verify(getAllPropertiesUseCase, times(1)).invoke()
    }

    @Test
    fun searchProperties_ignoresFullListWritesAndFollowsSearchResults() = runTest {
        setupMocks()
        val fullListFlow = MutableStateFlow(fakeProperties)
        val criteria = PropertySearchCriteria(minPrice = 250000.0)
        val searchFlow = MutableStateFlow(listOf(fakeProperties[0]))
        whenever(getAllPropertiesUseCase()).thenReturn(fullListFlow)
        whenever(searchPropertiesUseCase(criteria)).thenReturn(searchFlow)
        whenever(updateMissingLocationUseCase()).thenReturn(0)

        val viewModel = createViewModel()

        viewModel.uiState.test {
            awaitLoaded()
            viewModel.searchProperties(criteria)
            assertEquals(listOf(fakeProperties[0]), (expectMostRecentItem() as PropertyUiState.Success).properties)

            // A background write on the full list must not replace the filtered list
            fullListFlow.value = emptyList()
            expectNoEvents()
            assertEquals(0, fullListFlow.subscriptionCount.value)

            // The filtered list itself is live
            searchFlow.value = emptyList()
            val state = awaitItem() as PropertyUiState.Success
            assertTrue(state.isFiltered)
            assertEquals(emptyList<Property>(), state.properties)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun useCaseCallThrows_emitsErrorThenResetRestarts() = runTest {
        setupMocks()
        whenever(getAllPropertiesUseCase())
            .thenThrow(RuntimeException("DB error"))
            .thenReturn(flowOf(fakeProperties))
        whenever(updateMissingLocationUseCase()).thenReturn(0)

        val viewModel = createViewModel()

        viewModel.uiState.test {
            val error = awaitLoaded()
            assertTrue(error is PropertyUiState.Error)
            assertEquals("DB error", (error as PropertyUiState.Error).message)

            viewModel.resetProperties()

            assertEquals(fakeProperties, (expectMostRecentItem() as PropertyUiState.Success).properties)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun onPropertySaved_added_notMatchingCriteria_raisesAddedWarningUntilDismissed() = runTest {
        setupMocks()
        val criteria = PropertySearchCriteria(minPrice = 250000.0)
        whenever(getAllPropertiesUseCase()).thenReturn(flowOf(fakeProperties))
        whenever(searchPropertiesUseCase(criteria)).thenReturn(flowOf(listOf(fakeProperties[0])))
        whenever(updateMissingLocationUseCase()).thenReturn(0)

        val viewModel = createViewModel()

        viewModel.uiState.test {
            awaitLoaded()
            viewModel.searchProperties(criteria)

            viewModel.onPropertySaved("prop-2", SavedPropertyChange.Added)

            val warned = expectMostRecentItem() as PropertyUiState.Success
            assertEquals(SavedPropertyChange.Added, warned.outOfFiltersWarning)
            // The detail is still requested and the filtered list is kept
            assertEquals("prop-2", warned.addedPropertyId)
            assertTrue(warned.isFiltered)
            assertEquals(listOf(fakeProperties[0]), warned.properties)

            // Clearing the navigation signal must not hide the warning
            viewModel.updateAddedProperty(null)
            assertEquals(
                SavedPropertyChange.Added,
                (expectMostRecentItem() as PropertyUiState.Success).outOfFiltersWarning
            )

            viewModel.dismissOutOfFiltersWarning()
            assertNull((expectMostRecentItem() as PropertyUiState.Success).outOfFiltersWarning)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun onPropertySaved_matchingCriteria_noWarning() = runTest {
        setupMocks()
        val criteria = PropertySearchCriteria(minPrice = 250000.0)
        whenever(getAllPropertiesUseCase()).thenReturn(flowOf(fakeProperties))
        whenever(searchPropertiesUseCase(criteria)).thenReturn(flowOf(listOf(fakeProperties[0])))
        whenever(updateMissingLocationUseCase()).thenReturn(0)

        val viewModel = createViewModel()

        viewModel.uiState.test {
            awaitLoaded()
            viewModel.searchProperties(criteria)

            viewModel.onPropertySaved("prop-1", SavedPropertyChange.Edited)

            assertNull((expectMostRecentItem() as PropertyUiState.Success).outOfFiltersWarning)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun onPropertySaved_withoutFilters_noWarning() = runTest {
        setupMocks()
        whenever(getAllPropertiesUseCase()).thenReturn(flowOf(fakeProperties))
        whenever(updateMissingLocationUseCase()).thenReturn(0)

        val viewModel = createViewModel()

        viewModel.uiState.test {
            awaitLoaded()

            viewModel.onPropertySaved("unknown-prop", SavedPropertyChange.Added)

            val state = expectMostRecentItem() as PropertyUiState.Success
            assertNull(state.outOfFiltersWarning)
            assertEquals("unknown-prop", state.addedPropertyId)
            cancelAndIgnoreRemainingEvents()
        }
        verify(searchPropertiesUseCase, never()).invoke(any())
    }

    @Test
    fun resetProperties_clearsOutOfFiltersWarning() = runTest {
        setupMocks()
        val criteria = PropertySearchCriteria(minPrice = 250000.0)
        whenever(getAllPropertiesUseCase()).thenReturn(flowOf(fakeProperties))
        whenever(searchPropertiesUseCase(criteria)).thenReturn(flowOf(listOf(fakeProperties[0])))
        whenever(updateMissingLocationUseCase()).thenReturn(0)

        val viewModel = createViewModel()

        viewModel.uiState.test {
            awaitLoaded()
            viewModel.searchProperties(criteria)
            viewModel.onPropertySaved("prop-2", SavedPropertyChange.Added)
            assertEquals(
                SavedPropertyChange.Added,
                (expectMostRecentItem() as PropertyUiState.Success).outOfFiltersWarning
            )

            viewModel.resetProperties()

            assertNull((expectMostRecentItem() as PropertyUiState.Success).outOfFiltersWarning)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun onPropertySaved_edited_notMatchingCriteria_raisesEditedWarning() = runTest {
        setupMocks()
        val criteria = PropertySearchCriteria(minPrice = 250000.0)
        whenever(getAllPropertiesUseCase()).thenReturn(flowOf(fakeProperties))
        whenever(searchPropertiesUseCase(criteria)).thenReturn(flowOf(listOf(fakeProperties[0])))
        whenever(updateMissingLocationUseCase()).thenReturn(0)

        val viewModel = createViewModel()

        viewModel.uiState.test {
            awaitLoaded()
            viewModel.searchProperties(criteria)

            viewModel.onPropertySaved("prop-2", SavedPropertyChange.Edited)

            val state = expectMostRecentItem() as PropertyUiState.Success
            assertEquals(SavedPropertyChange.Edited, state.outOfFiltersWarning)
            assertEquals("prop-2", state.addedPropertyId)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun onPropertySaved_matchingAfterUnacknowledgedWarning_clearsStaleWarning() = runTest {
        setupMocks()
        val criteria = PropertySearchCriteria(minPrice = 250000.0)
        val searchFlow = MutableStateFlow(listOf(fakeProperties[0]))
        whenever(getAllPropertiesUseCase()).thenReturn(flowOf(fakeProperties))
        whenever(searchPropertiesUseCase(criteria)).thenReturn(searchFlow)
        whenever(updateMissingLocationUseCase()).thenReturn(0)

        val viewModel = createViewModel()

        viewModel.uiState.test {
            awaitLoaded()
            viewModel.searchProperties(criteria)
            viewModel.onPropertySaved("prop-2", SavedPropertyChange.Edited)
            assertEquals(
                SavedPropertyChange.Edited,
                (expectMostRecentItem() as PropertyUiState.Success).outOfFiltersWarning
            )

            // The warning was never acknowledged, then the property is edited again to match
            searchFlow.value = fakeProperties
            viewModel.onPropertySaved("prop-2", SavedPropertyChange.Edited)

            assertNull((expectMostRecentItem() as PropertyUiState.Success).outOfFiltersWarning)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun onPropertySaved_filtersResetDuringCheck_ignoresResult() = runTest {
        setupMocks()
        val criteria = PropertySearchCriteria(minPrice = 250000.0)
        val checkGate = CompletableDeferred<Unit>()
        whenever(getAllPropertiesUseCase()).thenReturn(flowOf(fakeProperties))
        whenever(searchPropertiesUseCase(criteria)).thenReturn(
            // First call: the filtered list
            flowOf(listOf(fakeProperties[0])),
            // Second call: the check, held until the filters have been reset
            flow {
                checkGate.await()
                emit(listOf(fakeProperties[0]))
            }
        )
        whenever(updateMissingLocationUseCase()).thenReturn(0)

        val viewModel = createViewModel()

        viewModel.uiState.test {
            awaitLoaded()
            viewModel.searchProperties(criteria)
            viewModel.onPropertySaved("prop-2", SavedPropertyChange.Added)

            viewModel.resetProperties()
            checkGate.complete(Unit)
            advanceUntilIdle()

            val state = expectMostRecentItem() as PropertyUiState.Success
            assertFalse(state.isFiltered)
            assertNull(state.outOfFiltersWarning)
            cancelAndIgnoreRemainingEvents()
        }
    }
}

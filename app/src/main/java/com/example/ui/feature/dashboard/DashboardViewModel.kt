package com.example.ui.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.ApiClient
import com.example.data.remote.Note
import com.example.data.remote.NoteCreateRequest
import com.example.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

import com.example.data.remote.NoteUpdateRequest
import com.example.data.remote.NoteCounts
import com.example.data.remote.Pot
import com.example.data.remote.PotCreateRequest

sealed interface DashboardState {
    object Loading : DashboardState
    data class Success(
        val notes: List<Note>,
        val pots: List<Pot>,
        val counts: NoteCounts? = null,
        val selectedFilter: String = "all",
        val selectedPotId: String? = null,
        val searchQuery: String = "",
        val isLoadingMore: Boolean = false,
        val isLastPage: Boolean = false
    ) : DashboardState
    data class Error(val message: String) : DashboardState
}

class DashboardViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<DashboardState>(DashboardState.Loading)
    val uiState: StateFlow<DashboardState> = _uiState.asStateFlow()

    private var cachedPots = emptyList<Pot>()
    private val loadedNotes = mutableListOf<Note>()
    private var currentPage = 1
    private var isLastPage = false
    private var isCurrentlyLoading = false
    private val pageSize = 50

    var selectedFilter = "all"
        private set
    var selectedPotId: String? = null
        private set
    var searchQuery = ""
        private set

    private var cachedCounts: NoteCounts? = null
    private var loadJob: kotlinx.coroutines.Job? = null

    init {
        loadNotes(reset = true)
        viewModelScope.launch {
            authRepository.sessionRefreshed.collect {
                loadNotes(reset = true)
            }
        }
    }

    fun setFilter(filter: String) {
        if (selectedFilter == filter && selectedPotId == null) return
        selectedFilter = filter
        selectedPotId = null
        applyLocalFilters()
    }

    fun selectPot(potId: String?) {
        if (selectedPotId == potId) return
        selectedPotId = potId
        selectedFilter = "all"
        applyLocalFilters()
    }

    fun setSearchQuery(query: String) {
        if (searchQuery == query) return
        searchQuery = query
        applyLocalFilters()
    }

    private fun applyLocalFilters() {
        var filteredNotes = loadedNotes.toList()
        
        // Filter by tab/pot
        if (selectedFilter == "starred") {
            filteredNotes = filteredNotes.filter { it.isStarred }
        } else if (selectedFilter == "pinned") {
            filteredNotes = filteredNotes.filter { it.isPinned }
        } else if (selectedPotId != null) {
            filteredNotes = filteredNotes.filter { it.pot_id == selectedPotId }
        }

        // Filter by search
        if (searchQuery.isNotBlank()) {
            filteredNotes = filteredNotes.filter { 
                it.title.contains(searchQuery, ignoreCase = true) || 
                it.content.contains(searchQuery, ignoreCase = true) 
            }
        }

        _uiState.value = DashboardState.Success(
            notes = filteredNotes,
            pots = cachedPots,
            counts = cachedCounts,
            selectedFilter = selectedFilter,
            selectedPotId = selectedPotId,
            searchQuery = searchQuery,
            isLoadingMore = isCurrentlyLoading,
            isLastPage = isLastPage
        )
    }

    fun loadNotes(reset: Boolean = true) {
        if (isCurrentlyLoading && !reset) return
        if (!reset && isLastPage) return

        isCurrentlyLoading = true
        if (reset) {
            loadJob?.cancel() // Cancel active fetches when resetting
        }
        
        loadJob = viewModelScope.launch {
            if (reset) {
                currentPage = 1
                isLastPage = false
                loadedNotes.clear()
                _uiState.value = DashboardState.Loading
            } else {
                val currentState = _uiState.value
                if (currentState is DashboardState.Success) {
                    _uiState.value = currentState.copy(isLoadingMore = true)
                }
            }

            try {
                val client = ApiClient.getCurrentClient()
                val token = ApiClient.authToken ?: throw Exception("Not logged in")
                
                // Only re-fetch pots and counts on full reset, saving bandwidth if paginating
                if (reset) {
                    val potsResult = client.fetchPots(token)
                    if (potsResult.isSuccess) {
                        cachedPots = potsResult.getOrThrow()
                    }
                    
                    val countsResult = client.fetchCounts(token)
                    if (countsResult.isSuccess) {
                        cachedCounts = countsResult.getOrThrow()
                    }
                }

                val result = client.fetchNotes(
                    sessionToken = token,
                    page = currentPage,
                    limit = pageSize
                )
                
                if (result.isSuccess) {
                    val newNotes = result.getOrThrow().data
                    loadedNotes.addAll(newNotes)
                    
                    if (newNotes.size < pageSize) {
                        isLastPage = true
                    } else {
                        currentPage++
                    }

                    // Apply filters securely in memory
                    applyLocalFilters()
                } else {
                    if (reset) {
                        _uiState.value = DashboardState.Error(result.exceptionOrNull()?.message ?: "Failed to load notes")
                    } else {
                        val currentState = _uiState.value
                        if (currentState is DashboardState.Success) {
                            _uiState.value = currentState.copy(isLoadingMore = false)
                        }
                    }
                }
            } catch (e: Exception) {
                if (reset) {
                    _uiState.value = DashboardState.Error(e.message ?: "Failed to load notes")
                } else {
                    val currentState = _uiState.value
                    if (currentState is DashboardState.Success) {
                        _uiState.value = currentState.copy(isLoadingMore = false)
                    }
                }
            } finally {
                isCurrentlyLoading = false
            }
        }
    }

    fun addNote(request: NoteCreateRequest, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val client = ApiClient.getCurrentClient()
                val token = ApiClient.authToken ?: throw Exception("Not logged in")
                val result = client.createNote(token, request)
                if (result.isSuccess) {
                    onSuccess()
                    loadNotes(reset = true) // Refresh list
                } else {
                    onError(result.exceptionOrNull()?.message ?: "Failed to add note")
                }
            } catch (e: Exception) {
                onError(e.message ?: "Failed to add note")
            }
        }
    }

    fun addPot(name: String, color: String?, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val client = ApiClient.getCurrentClient()
                val token = ApiClient.authToken ?: throw Exception("Not logged in")
                val request = PotCreateRequest(name = name, color = color)
                val result = client.createPot(token, request)
                if (result.isSuccess) {
                    onSuccess()
                    loadNotes(reset = true) // Refresh list including folders
                } else {
                    onError(result.exceptionOrNull()?.message ?: "Failed to add pot")
                }
            } catch (e: Exception) {
                onError(e.message ?: "Failed to add pot")
            }
        }
    }

    fun editNote(id: String, request: NoteUpdateRequest, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val client = ApiClient.getCurrentClient()
                val token = ApiClient.authToken ?: throw Exception("Not logged in")
                val result = client.updateNote(token, id, request)
                if (result.isSuccess) {
                    onSuccess()
                    loadNotes(reset = true) // Refresh list
                } else {
                    onError(result.exceptionOrNull()?.message ?: "Failed to update note")
                }
            } catch (e: Exception) {
                onError(e.message ?: "Failed to update note")
            }
        }
    }

    fun logout(onLogoutComplete: () -> Unit) {
        viewModelScope.launch {
            authRepository.logout()
            onLogoutComplete()
        }
    }
}


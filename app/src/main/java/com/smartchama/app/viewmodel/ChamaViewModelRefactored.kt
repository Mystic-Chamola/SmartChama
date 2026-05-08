package com.smartchama.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.DocumentSnapshot
import com.smartchama.app.data.ChamaRepository
import com.smartchama.app.domain.CalculateInsightsUseCase
import com.smartchama.app.model.ActivityItem
import com.smartchama.app.model.Chama
import com.smartchama.app.model.Contribution
import com.smartchama.app.model.Insights
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ChamaViewModelRefactored @Inject constructor(
    private val repository: ChamaRepository,
    private val insightsUseCase: CalculateInsightsUseCase
) : ViewModel() {

    // --- UI state exposed as immutable StateFlow ---
    private val _chama = MutableStateFlow<Chama?>(null)
    val chama: StateFlow<Chama?> = _chama.asStateFlow()

    // Full list of contributions (used for insights & leaderboard – not displayed directly)
    private val _contributions = MutableStateFlow<List<Contribution>>(emptyList())
    val contributions: StateFlow<List<Contribution>> = _contributions.asStateFlow()

    // Paginated contributions for UI display
    private val _pagedContributions = MutableStateFlow<List<Contribution>>(emptyList())
    val pagedContributions: StateFlow<List<Contribution>> = _pagedContributions.asStateFlow()

    private var lastVisibleDocument: DocumentSnapshot? = null
    private val _hasMoreData = MutableStateFlow(true)
    val hasMoreData: StateFlow<Boolean> = _hasMoreData.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private val pageSize = 20

    private val _totalSavings = MutableStateFlow(0.0)
    val totalSavings: StateFlow<Double> = _totalSavings.asStateFlow()

    private val _insights = MutableStateFlow(Insights())
    val insights: StateFlow<Insights> = _insights.asStateFlow()

    private val _leaderboard = MutableStateFlow<List<LeaderboardEntry>>(emptyList())
    val leaderboard: StateFlow<List<LeaderboardEntry>> = _leaderboard.asStateFlow()

    private val _userChamas = MutableStateFlow<List<Chama>>(emptyList())
    val userChamas: StateFlow<List<Chama>> = _userChamas.asStateFlow()

    private val _userChamasState = MutableStateFlow<UserChamasState>(UserChamasState.Loading)
    val userChamasState: StateFlow<UserChamasState> = _userChamasState.asStateFlow()

    private val _chamaDetailsState = MutableStateFlow<ChamaDetailsState>(ChamaDetailsState.Loading)
    val chamaDetailsState: StateFlow<ChamaDetailsState> = _chamaDetailsState.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _userNames = MutableStateFlow<Map<String, String>>(emptyMap())
    val userNames: StateFlow<Map<String, String>> = _userNames.asStateFlow()

    private val _activities = MutableStateFlow<List<ActivityItem>>(emptyList())
    val activities: StateFlow<List<ActivityItem>> = _activities.asStateFlow()

    // Internal state
    private var currentChamaId: String? = null

    data class LeaderboardEntry(
        val userId: String,
        val userName: String,
        val totalAmount: Double,
        val role: String = "member"
    )

    init {
        // Observe user's chama IDs and load all chamas
        viewModelScope.launch {
            _userChamasState.value = UserChamasState.Loading
            repository.observeUserChamaIds().collect { chamaIds ->
                if (chamaIds.isEmpty()) {
                    _userChamas.value = emptyList()
                    _userChamasState.value = UserChamasState.Empty
                    return@collect
                }
                val chamas = mutableListOf<Chama>()
                for (id in chamaIds) {
                    repository.getChamaOnce(id)?.let { chamas.add(it) }
                }
                _userChamas.value = chamas
                _userChamasState.value = UserChamasState.Data(chamas)
                if (currentChamaId == null && chamas.isNotEmpty()) {
                    selectChama(chamas.first().id)
                }
            }
        }
    }

    // ----------------------------------------------------------------------
    // Pagination functions
    // ----------------------------------------------------------------------
    private fun loadFirstPage() {
        val chamaId = currentChamaId ?: return
        viewModelScope.launch {
            _isLoadingMore.value = true
            val result = repository.getContributionsPage(chamaId, pageSize, null)
            _isLoadingMore.value = false
            result.onSuccess { (contributions, lastDoc) ->
                _pagedContributions.value = contributions
                lastVisibleDocument = lastDoc
                _hasMoreData.value = contributions.size == pageSize
            }.onFailure { e ->
                _error.value = e.message
            }
        }
    }

    private fun loadNextPage() {
        if (!_hasMoreData.value || _isLoadingMore.value || lastVisibleDocument == null) return
        val chamaId = currentChamaId ?: return
        viewModelScope.launch {
            _isLoadingMore.value = true
            val result = repository.getContributionsPage(chamaId, pageSize, lastVisibleDocument)
            _isLoadingMore.value = false
            result.onSuccess { (newContributions, lastDoc) ->
                val updatedList = _pagedContributions.value.toMutableList()
                updatedList.addAll(newContributions)
                _pagedContributions.value = updatedList
                lastVisibleDocument = lastDoc
                _hasMoreData.value = newContributions.size == pageSize
            }.onFailure { e ->
                _error.value = e.message
            }
        }
    }

    // ----------------------------------------------------------------------
    // Chama selection and data streams
    // ----------------------------------------------------------------------
    fun selectChama(chamaId: String) {
        if (chamaId == currentChamaId) return
        currentChamaId = chamaId

        // Reset pagination state
        _pagedContributions.value = emptyList()
        lastVisibleDocument = null
        _hasMoreData.value = true
        _isLoadingMore.value = false
        loadFirstPage()

        // Observe chama document
        viewModelScope.launch {
            _chamaDetailsState.value = ChamaDetailsState.Loading
            repository.observeChama(chamaId).collect { chama ->
                if (chama != null) {
                    _chamaDetailsState.value = ChamaDetailsState.Data(chama)
                    _chama.value = chama
                    _totalSavings.value = chama.totalSavings
                    chama.members.map { it.userId }.let { userIds ->
                        observeUserNames(userIds)
                    }
                } else {
                    _chamaDetailsState.value = ChamaDetailsState.NotFound
                    _chama.value = null
                }
            }
        }

        // Observe full contributions list (used for insights, leaderboard, activity feed)
        // This stream runs in background and does not affect UI pagination.
        viewModelScope.launch {
            repository.observeContributions(chamaId).collect { allContribs ->
                _contributions.value = allContribs
                _totalSavings.value = allContribs.sumOf { it.amount }
                updateDerivedData(allContribs)
            }
        }
    }

    private fun observeUserNames(userIds: List<String>) {
        viewModelScope.launch {
            repository.observeUserNames(userIds).collect { names ->
                _userNames.value = names
                updateLeaderboardWithNames(_contributions.value, names)
                updateActivitiesWithNames(_contributions.value, names)
            }
        }
    }

    private suspend fun updateDerivedData(contributions: List<Contribution>) {
        val currentUserId = repository.getCurrentUserId()
        val insights = insightsUseCase(contributions, currentUserId)
        _insights.value = insights
        updateLeaderboardWithNames(contributions, _userNames.value)
        updateActivitiesWithNames(contributions, _userNames.value)
    }

    private fun updateLeaderboardWithNames(contributions: List<Contribution>, names: Map<String, String>) {
        val grouped = contributions.groupBy { it.userId }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
        val entries = grouped.map { (userId, total) ->
            LeaderboardEntry(
                userId = userId,
                userName = names[userId] ?: "Loading...",
                totalAmount = total,
                role = _chama.value?.members?.find { it.userId == userId }?.role ?: "member"
            )
        }.sortedByDescending { it.totalAmount }.take(5)
        _leaderboard.value = entries
    }

    private fun updateActivitiesWithNames(contributions: List<Contribution>, names: Map<String, String>) {
        val items = contributions.map { contrib ->
            ActivityItem.ContributionActivity(
                id = contrib.id,
                amount = contrib.amount,
                userId = contrib.userId,
                timestamp = contrib.timestamp,
                userName = names[contrib.userId] ?: "Loading...",
                role = _chama.value?.members?.find { it.userId == contrib.userId }?.role ?: "member",
                chamaId = currentChamaId ?: "",
                category = contrib.category
            )
        }.sortedByDescending { it.timestamp }
        _activities.value = items
    }

    // --- Public helpers ---
    fun getCurrentUserId(): String = repository.getCurrentUserId()

    fun isCurrentUserAdmin(): Boolean {
        val chama = _chama.value ?: return false
        return chama.isUserAdmin(repository.getCurrentUserId())
    }

    fun refresh() {
        currentChamaId?.let { selectChama(it) }
    }

    fun refreshPagedContributions() {
        loadFirstPage()
    }

    fun loadMoreContributions() {
        loadNextPage()
    }

    // --- Write operations with defensive validation ---
    fun createChama(name: String, onSuccess: (String) -> Unit) {
        // Defensive validation
        val trimmed = name.trim()
        if (trimmed.isBlank()) {
            _error.value = "Chama name cannot be empty"
            return
        }
        if (trimmed.length > 50) {
            _error.value = "Chama name must be ≤ 50 characters"
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            val result = repository.createChama(trimmed)
            _isLoading.value = false
            result.onSuccess(onSuccess).onFailure { e -> _error.value = e.message }
        }
    }

    fun joinChama(inviteCode: String, onSuccess: (String) -> Unit) {
        // Defensive validation
        val trimmed = inviteCode.trim().uppercase()
        if (trimmed.isBlank()) {
            _error.value = "Invite code cannot be empty"
            return
        }
        if (trimmed.length != 6 || !trimmed.matches(Regex("^[A-Z0-9]{6}$"))) {
            _error.value = "Invite code must be exactly 6 letters/numbers"
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            val result = repository.joinChama(trimmed)
            _isLoading.value = false
            result.onSuccess(onSuccess).onFailure { e -> _error.value = e.message }
        }
    }

    fun addContribution(amount: Double, category: String = "General", onComplete: (Boolean, String?) -> Unit) {
        val chamaId = currentChamaId ?: return onComplete(false, "No chama selected")
        if (amount <= 0) {
            onComplete(false, "Amount must be greater than 0")
            return
        }
        if (amount > 10_000_000) {
            onComplete(false, "Amount cannot exceed 10,000,000 KES")
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.addContribution(chamaId, amount, category)
            _isLoading.value = false
            result.onSuccess { onComplete(true, null) }
                .onFailure { onComplete(false, it.message) }
        }
    }

    fun updateContribution(chamaId: String, contributionId: String, newAmount: Double, onComplete: (Boolean, String?) -> Unit) {
        if (newAmount <= 0) {
            onComplete(false, "Amount must be greater than 0")
            return
        }
        if (newAmount > 10_000_000) {
            onComplete(false, "Amount cannot exceed 10,000,000 KES")
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.updateContribution(chamaId, contributionId, newAmount)
            _isLoading.value = false
            result.onSuccess { onComplete(true, null) }
                .onFailure { onComplete(false, it.message) }
        }
    }

    fun deleteContribution(chamaId: String, contributionId: String, onComplete: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.deleteContribution(chamaId, contributionId)
            _isLoading.value = false
            result.onSuccess { onComplete(true, null) }
                .onFailure { onComplete(false, it.message) }
        }
    }

    fun promoteMember(chamaId: String, userId: String, onComplete: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.promoteMember(chamaId, userId)
            _isLoading.value = false
            result.onSuccess { onComplete(true, null) }
                .onFailure { onComplete(false, it.message) }
        }
    }

    fun removeMember(chamaId: String, userId: String, onComplete: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = repository.removeMember(chamaId, userId)
            _isLoading.value = false
            result.onSuccess { onComplete(true, null) }
                .onFailure { onComplete(false, it.message) }
        }
    }

    // --- Error clearing for Snackbar ---
    fun clearError() {
        _error.value = null
    }

    override fun onCleared() {
        super.onCleared()
        // All repository flows are automatically cancelled via viewModelScope
    }

    sealed class ChamaDetailsState {
        object Loading : ChamaDetailsState()
        data class Data(val chama: Chama) : ChamaDetailsState()
        data class Error(val message: String) : ChamaDetailsState()
        object NotFound : ChamaDetailsState()
    }

    sealed class UserChamasState {
        object Loading : UserChamasState()
        object Empty : UserChamasState()
        data class Data(val chamas: List<Chama>) : UserChamasState()
        data class Error(val message: String) : UserChamasState()
    }
}
package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.repository.ChahSamosaRepository
import com.example.domain.model.ApiResult
import com.example.domain.model.PipelineStep
import com.example.domain.model.PipelineTrigger
import com.example.domain.model.PlatformRuleItem
import com.example.domain.model.TriggerExecutionTrace
import com.example.domain.model.VendorBypassAlert
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OpsUiState(
    val isLoading: Boolean = false,
    val triggers: List<PipelineTrigger> = emptyList(),
    val selectedTriggerCode: String = "TRG_WALKIN_ORDER_PAY",
    val allSteps: List<PipelineStep> = emptyList(),
    val rules: List<PlatformRuleItem> = emptyList(),
    val traces: List<TriggerExecutionTrace> = emptyList(),
    val bypassAlerts: List<VendorBypassAlert> = emptyList(),
    val isSaving: Boolean = false,
    val bannerMessage: String? = null,
    val error: ApiResult.Error? = null,
) {
    val activeTriggerSteps: List<PipelineStep>
        get() = allSteps.filter { it.triggerCode == selectedTriggerCode }.sortedBy { it.stepOrder }
}

class OpsViewModel(
    private val repository: ChahSamosaRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(OpsUiState())
    val uiState: StateFlow<OpsUiState> = _uiState.asStateFlow()

    private var refreshJob: Job? = null
    private var fetchedUserId: String = ""
    private var lastFetchedAtMs: Long = 0L

    fun refreshAll(forceRefresh: Boolean = true, userId: String? = null) {
        val now = System.currentTimeMillis()
        val sameUser = userId == null || userId == fetchedUserId
        val hasCached = _uiState.value.triggers.isNotEmpty() || _uiState.value.rules.isNotEmpty()
        if (!forceRefresh && sameUser && hasCached && (now - lastFetchedAtMs) < OPS_TTL_MS) {
            return
        }
        if (refreshJob?.isActive == true && !forceRefresh) return
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            coroutineScope {
                val pipeDeferred = async { repository.fetchOpsPipelines() }
                val rulesDeferred = async { repository.fetchOpsRules() }
                val tracesDeferred = async { repository.fetchOpsTraces() }
                val bypassDeferred = async { repository.fetchOpsBypassAlerts() }

                val pipeRes = pipeDeferred.await()
                val rulesRes = rulesDeferred.await()
                val traceRes = tracesDeferred.await()
                val bypassRes = bypassDeferred.await()

                if (pipeRes is ApiResult.Success) {
                    if (userId != null) fetchedUserId = userId
                    lastFetchedAtMs = System.currentTimeMillis()
                }

                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        triggers = if (pipeRes is ApiResult.Success) pipeRes.data.first else state.triggers,
                        allSteps = if (pipeRes is ApiResult.Success) pipeRes.data.second else state.allSteps,
                        selectedTriggerCode = if (pipeRes is ApiResult.Success) {
                            state.selectedTriggerCode.ifBlank {
                                pipeRes.data.first.firstOrNull()?.triggerCode ?: "TRG_WALKIN_ORDER_PAY"
                            }
                        } else {
                            state.selectedTriggerCode
                        },
                        error = if (pipeRes is ApiResult.Error) pipeRes else null,
                        rules = if (rulesRes is ApiResult.Success) rulesRes.data else state.rules,
                        traces = if (traceRes is ApiResult.Success) traceRes.data else state.traces,
                        bypassAlerts = if (bypassRes is ApiResult.Success) bypassRes.data else state.bypassAlerts,
                    )
                }
            }
        }
    }

    fun clearSessionState() {
        refreshJob?.cancel()
        fetchedUserId = ""
        lastFetchedAtMs = 0L
        _uiState.value = OpsUiState()
    }

    fun selectTrigger(triggerCode: String) {
        _uiState.update { it.copy(selectedTriggerCode = triggerCode) }
    }

    fun toggleStepEnabled(stepId: String) {
        _uiState.update { state ->
            state.copy(
                allSteps = state.allSteps.map {
                    if (it.id == stepId) it.copy(isEnabled = !it.isEnabled) else it
                },
            )
        }
    }

    fun moveStep(stepId: String, direction: Int) {
        _uiState.update { state ->
            val current = state.activeTriggerSteps.toMutableList()
            val idx = current.indexOfFirst { it.id == stepId }
            val target = idx + direction
            if (idx < 0 || target !in current.indices) return@update state
            val moved = current.removeAt(idx)
            current.add(target, moved)
            val reindexed = current.mapIndexed { i, step -> step.copy(stepOrder = i + 1) }
            val otherSteps = state.allSteps.filter { it.triggerCode != state.selectedTriggerCode }
            state.copy(allSteps = otherSteps + reindexed)
        }
    }

    fun commitActivePipeline() {
        val state = _uiState.value
        val triggerCode = state.selectedTriggerCode
        val steps = state.activeTriggerSteps
        if (steps.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null) }
            when (val res = repository.saveOpsPipelineSteps(triggerCode, steps)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            bannerMessage = "Updated $triggerCode in D1 & purged Workers KV globally!",
                        )
                    }
                    refreshAll(forceRefresh = true)
                }
                is ApiResult.Error -> _uiState.update { it.copy(isSaving = false, error = res) }
            }
        }
    }

    fun updateRule(ruleKey: String, newValue: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null) }
            when (val res = repository.saveOpsRule(ruleKey, newValue)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            bannerMessage = "Rule $ruleKey saved & /bootstrap ETag invalidated",
                        )
                    }
                    refreshAll(forceRefresh = true)
                }
                is ApiResult.Error -> _uiState.update { it.copy(isSaving = false, error = res) }
            }
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(bannerMessage = null) }
    }

    companion object {
        private const val OPS_TTL_MS = 45_000L
    }

    class Factory(private val repository: ChahSamosaRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = OpsViewModel(repository) as T
    }
}

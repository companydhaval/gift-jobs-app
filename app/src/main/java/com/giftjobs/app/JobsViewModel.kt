package com.giftjobs.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.giftjobs.app.data.Feed
import com.giftjobs.app.data.Job
import com.giftjobs.app.data.JobRepository
import com.giftjobs.app.data.Prefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UiState(
    val jobs: List<Job> = emptyList(),
    val updatedAt: String? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val newIds: Set<String> = emptySet(),
    val saved: List<Job> = emptyList(),
)

class JobsViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = JobRepository(app)
    val prefs = Prefs(app)

    private val _state = MutableStateFlow(UiState(saved = prefs.savedJobs()))
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repo.loadCached()?.let { feed -> _state.update { it.copy(jobs = feed.jobs, updatedAt = feed.updatedAt) } }
            refresh()
        }
    }

    fun refresh() {
        if (_state.value.loading) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            runCatching { repo.fetch() }
                .onSuccess { feed -> show(feed) }
                .onFailure { _state.update { s -> s.copy(error = "Couldn't update — check your internet. Showing the last saved list.") } }
            _state.update { it.copy(loading = false) }
        }
    }

    private fun show(feed: Feed) {
        val ids = feed.jobs.map { it.id }.toSet()
        val fresh = if (prefs.hasSeenList) ids - prefs.seenIds else emptySet()
        prefs.seenIds = ids
        prefs.alertedIds = prefs.alertedIds + ids // no alert for jobs already seen in the app
        _state.update {
            it.copy(jobs = feed.jobs, updatedAt = feed.updatedAt, error = null, newIds = it.newIds + fresh)
        }
    }

    fun toggleSaved(job: Job) {
        prefs.toggleSaved(job)
        _state.update { it.copy(saved = prefs.savedJobs()) }
    }
}

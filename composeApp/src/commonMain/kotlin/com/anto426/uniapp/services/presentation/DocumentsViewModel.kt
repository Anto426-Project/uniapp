package com.anto426.uniapp.services.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anto426.uniapp.data.UniGateway
import com.anto426.uniapp.data.asUniRepository
import com.anto426.uniapp.localization.readAppString
import com.anto426.uniapp.presentation.FeatureLoadState
import com.anto426.uniapp.presentation.userMessage
import com.anto426.unisdk.model.UniversityDocument
import com.anto426.unisdk.model.UniversityDocumentSort
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uniapp.composeapp.generated.resources.*

data class DocumentsUiState(
    val query: String = "",
    val items: List<UniversityDocument> = emptyList(),
    val total: Int = 0,
    val hasMore: Boolean = false,
    val isSearching: Boolean = false,
    val isLoadingMore: Boolean = false,
    val loadState: FeatureLoadState = FeatureLoadState.Loading,
    val errorMessage: String? = null,
)

class DocumentsViewModel(
    private val dataSource: UniGateway,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(DocumentsUiState())
    val uiState: StateFlow<DocumentsUiState> = mutableUiState.asStateFlow()

    private val repository = dataSource.asUniRepository(viewModelScope)
    private var searchJob: Job? = null

    init {
        loadPage(offset = 0, append = false, debounceMillis = 0L)
    }

    fun updateQuery(query: String) {
        if (query == mutableUiState.value.query) return
        mutableUiState.update { it.copy(query = query) }
        loadPage(offset = 0, append = false, debounceMillis = 300L)
    }

    fun refresh() {
        loadPage(offset = 0, append = false, debounceMillis = 0L)
    }

    fun loadMore() {
        val current = mutableUiState.value
        if (!current.hasMore || current.isLoadingMore || current.loadState == FeatureLoadState.Loading) return
        loadPage(offset = current.items.size, append = true, debounceMillis = 0L)
    }

    private fun loadPage(
        offset: Int,
        append: Boolean,
        debounceMillis: Long,
    ) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (debounceMillis > 0L) delay(debounceMillis)
            val snapshot = mutableUiState.value
            mutableUiState.update {
                if (append) {
                    it.copy(isLoadingMore = true, errorMessage = null)
                } else {
                    it.copy(
                        loadState = if (it.items.isEmpty()) FeatureLoadState.Loading else FeatureLoadState.Content,
                        isSearching = it.items.isNotEmpty(),
                        errorMessage = null,
                        isLoadingMore = false,
                    )
                }
            }
            try {
                val page = repository.services.searchDocuments(
                    query = snapshot.query,
                    offset = offset,
                    limit = PAGE_SIZE,
                    sort = UniversityDocumentSort.DATE,
                )
                mutableUiState.update { current ->
                    val merged = if (append) {
                        (current.items + page.items).distinctBy(UniversityDocument::id)
                    } else {
                        page.items
                    }
                    current.copy(
                        items = merged,
                        total = page.total,
                        hasMore = merged.size < page.total && page.items.isNotEmpty(),
                        isSearching = false,
                        isLoadingMore = false,
                        loadState = if (merged.isEmpty()) FeatureLoadState.Empty else FeatureLoadState.Content,
                        errorMessage = null,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                mutableUiState.update { current ->
                    current.copy(
                        isSearching = false,
                        isLoadingMore = false,
                        loadState = if (current.items.isEmpty()) FeatureLoadState.Error else FeatureLoadState.Content,
                        errorMessage = error.userMessage { readAppString(Res.string.ui_documents_load_error) },
                    )
                }
            }
        }
    }

    private companion object {
        const val PAGE_SIZE = 30
    }
}

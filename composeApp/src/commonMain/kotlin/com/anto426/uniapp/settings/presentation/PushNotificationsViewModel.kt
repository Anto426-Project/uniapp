package com.anto426.uniapp.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anto426.uniapp.data.UniGateway
import com.anto426.uniapp.data.asUniRepository
import com.anto426.uniapp.feedback.runtime.AppToastSink
import com.anto426.uniapp.feedback.runtime.error
import com.anto426.uniapp.localization.readAppString
import com.anto426.uniapp.presentation.userMessage
import com.anto426.unisdk.model.TransportNotificationPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uniapp.composeapp.generated.resources.*

data class TransportNotificationsUiState(
    val preferences: TransportNotificationPreferences? = null,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val loadFailed: Boolean = false,
)

class PushNotificationsViewModel(
    private val dataSource: UniGateway,
    private val toastSink: AppToastSink = AppToastSink.None,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(TransportNotificationsUiState())
    val uiState: StateFlow<TransportNotificationsUiState> = mutableUiState.asStateFlow()

    private val repository = dataSource.asUniRepository(viewModelScope)

    init {
        loadTransportPreferences(force = false)
    }

    fun loadTransportPreferences(force: Boolean = true) {
        if (!force && mutableUiState.value.preferences != null) return
        mutableUiState.update { it.copy(isLoading = true, loadFailed = false) }
        viewModelScope.launch {
            try {
                val state = repository.transport.loadNotifications()
                mutableUiState.update {
                    it.copy(
                        preferences = state.preferences,
                        isLoading = false,
                        loadFailed = false,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Throwable) {
                mutableUiState.update {
                    it.copy(
                        isLoading = false,
                        loadFailed = it.preferences == null,
                    )
                }
            }
        }
    }

    fun updateTransportPreferences(preferences: TransportNotificationPreferences) {
        val previous = mutableUiState.value.preferences
        mutableUiState.update { it.copy(preferences = preferences, isSaving = true) }
        viewModelScope.launch {
            try {
                val saved = repository.transport.saveNotificationPreferences(preferences)
                mutableUiState.update { it.copy(preferences = saved, isSaving = false) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                mutableUiState.update { it.copy(preferences = previous, isSaving = false) }
                toastSink.error(error.userMessage { readAppString(Res.string.ui_transport_action_failed) })
            }
        }
    }
}

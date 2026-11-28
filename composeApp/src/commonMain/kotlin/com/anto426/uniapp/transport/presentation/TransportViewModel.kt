package com.anto426.uniapp.transport.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anto426.uniapp.data.UniDatasets
import com.anto426.uniapp.data.UniGateway
import com.anto426.uniapp.data.asUniRepository
import com.anto426.uniapp.data.contract.TransportDayGroup
import com.anto426.uniapp.data.contract.TransportRouteOption
import com.anto426.uniapp.data.observeIn
import com.anto426.uniapp.data.transportContract
import com.anto426.uniapp.feedback.runtime.AppToastSink
import com.anto426.uniapp.feedback.runtime.error
import com.anto426.uniapp.feedback.runtime.success
import com.anto426.uniapp.localization.readAppString
import com.anto426.uniapp.presentation.FeatureLoadState
import com.anto426.uniapp.presentation.onRefresh
import com.anto426.uniapp.presentation.onRefreshFailure
import com.anto426.uniapp.presentation.userMessage
import com.anto426.unisdk.model.TransportApplication
import com.anto426.unisdk.model.TransportApplicationSubmission
import com.anto426.unisdk.model.TransportNotice
import com.anto426.unisdk.model.TransportRequirements
import com.anto426.unisdk.model.TransportSubscriptionRoute
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import uniapp.composeapp.generated.resources.*

typealias TransportDayUiState = TransportDayGroup

data class TransportUiState(
    val selectedTab: Int = 0,
    val days: List<TransportDayUiState> = emptyList(),
    val routes: List<TransportRouteOption> = emptyList(),
    val subscriptions: List<TransportSubscriptionRoute> = emptyList(),
    val currentApplication: TransportApplication? = null,
    val applicationHistory: List<TransportApplication> = emptyList(),
    val canSubmitApplication: Boolean = false,
    val notices: List<TransportNotice> = emptyList(),
    val requirements: TransportRequirements? = null,
    val isLoadingRequirements: Boolean = false,
    val isSubmittingApplication: Boolean = false,
    val isCancellingApplication: Boolean = false,
    val requestingSubscriptionRouteId: String? = null,
    val loadingSubscriptionPdfId: String? = null,
    val loadState: FeatureLoadState = FeatureLoadState.Loading,
    val errorMessage: String? = null,
)

class TransportViewModel(
    private val dataSource: UniGateway,
    private val toastSink: AppToastSink = AppToastSink.None,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(TransportUiState())
    val uiState: StateFlow<TransportUiState> = mutableUiState.asStateFlow()

    private val repository = dataSource.asUniRepository(viewModelScope)
    private val sharedData = repository.engine
    private val dataRequests = listOf(UniDatasets.Transport)

    private val dataObservation = sharedData.observeIn(
        viewModelScope,
        dataRequests,
        subscriptions = mutableUiState.subscriptionCount,
    ) { snapshot ->
        mutableUiState.update { it.copy(loadState = it.loadState.onRefresh(), errorMessage = null) }
        try {
            val transport = snapshot.transportContract(requireTransport = true)
            val hasAnySectionData = transport.reservations.isNotEmpty() ||
                transport.routes.isNotEmpty() ||
                transport.subscriptions.isNotEmpty() ||
                transport.currentApplication != null ||
                transport.applicationHistory.isNotEmpty() ||
                transport.canSubmitApplication ||
                transport.notices.isNotEmpty()
            mutableUiState.update { current ->
                current.copy(
                    days = transport.days,
                    routes = transport.routes,
                    subscriptions = transport.subscriptions,
                    currentApplication = transport.currentApplication,
                    applicationHistory = transport.applicationHistory,
                    canSubmitApplication = transport.canSubmitApplication,
                    notices = transport.notices,
                    loadState = if (hasAnySectionData) FeatureLoadState.Content else FeatureLoadState.Empty,
                )
            }
            snapshot.throwIfFailed()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            mutableUiState.update {
                it.copy(
                    loadState = it.loadState.onRefreshFailure(),
                    errorMessage = error.userMessage { getString(Res.string.msg_impossibile_caricare_le_prenotazioni_trasporto) },
                )
            }
        }
    }

    fun refresh(force: Boolean = false) {
        repository.transport.refresh(force)
        if (mutableUiState.value.selectedTab == 1 && mutableUiState.value.canSubmitApplication) {
            loadRequirements(force = true)
        }
    }

    fun selectTab(tab: Int) {
        val clamped = tab.coerceIn(0, 2)
        mutableUiState.update { it.copy(selectedTab = clamped) }
        if (clamped == 1 && mutableUiState.value.canSubmitApplication) {
            loadRequirements(force = false)
        }
    }

    fun requestSubscription(routeId: String) {
        if (mutableUiState.value.requestingSubscriptionRouteId != null) return
        mutableUiState.update { it.copy(requestingSubscriptionRouteId = routeId) }
        viewModelScope.launch {
            try {
                repository.transport.requestSubscription(routeId)
                toastSink.success(readAppString(Res.string.ui_transport_subscription_requested))
                repository.transport.refresh(force = true)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                toastSink.error(error.userMessage { readAppString(Res.string.ui_transport_action_failed) })
            } finally {
                mutableUiState.update { it.copy(requestingSubscriptionRouteId = null) }
            }
        }
    }

    fun openSubscriptionPdf(subscriptionId: String, onUrlReady: (String) -> Unit) {
        if (mutableUiState.value.loadingSubscriptionPdfId != null) return
        mutableUiState.update { it.copy(loadingSubscriptionPdfId = subscriptionId) }
        viewModelScope.launch {
            try {
                val url = repository.transport.loadSubscriptionPdfUrl(subscriptionId)
                onUrlReady(url)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                toastSink.error(error.userMessage { readAppString(Res.string.ui_transport_pdf_unavailable) })
            } finally {
                mutableUiState.update { it.copy(loadingSubscriptionPdfId = null) }
            }
        }
    }

    fun loadRequirements(force: Boolean = false) {
        if (!force && (mutableUiState.value.requirements != null || mutableUiState.value.isLoadingRequirements)) return
        mutableUiState.update { it.copy(isLoadingRequirements = true) }
        viewModelScope.launch {
            try {
                val reqs = repository.transport.loadRequirements()
                mutableUiState.update { it.copy(requirements = reqs, isLoadingRequirements = false) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                mutableUiState.update { it.copy(isLoadingRequirements = false) }
                toastSink.error(error.userMessage { readAppString(Res.string.ui_transport_action_failed) })
            }
        }
    }

    fun submitApplication(submission: TransportApplicationSubmission, onSubmitted: () -> Unit = {}) {
        if (mutableUiState.value.isSubmittingApplication) return
        mutableUiState.update { it.copy(isSubmittingApplication = true) }
        viewModelScope.launch {
            try {
                repository.transport.submitApplication(submission)
                toastSink.success(readAppString(Res.string.ui_transport_application_submitted))
                repository.transport.refresh(force = true)
                onSubmitted()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                toastSink.error(error.userMessage { readAppString(Res.string.ui_transport_action_failed) })
            } finally {
                mutableUiState.update { it.copy(isSubmittingApplication = false) }
            }
        }
    }

    fun cancelApplication(applicationNumber: String) {
        if (mutableUiState.value.isCancellingApplication) return
        mutableUiState.update { it.copy(isCancellingApplication = true) }
        viewModelScope.launch {
            try {
                repository.transport.cancelApplication(applicationNumber)
                toastSink.success(readAppString(Res.string.ui_transport_application_cancelled))
                repository.transport.refresh(force = true)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                toastSink.error(error.userMessage { readAppString(Res.string.ui_transport_action_failed) })
            } finally {
                mutableUiState.update { it.copy(isCancellingApplication = false) }
            }
        }
    }
}

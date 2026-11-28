package com.anto426.uniapp.transport.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anto426.uniapp.codes.CodeFormat
import com.anto426.uniapp.codes.DecodedCode
import com.anto426.uniapp.data.UniDatasets
import com.anto426.uniapp.data.UniGateway
import com.anto426.uniapp.data.asUniRepository
import com.anto426.uniapp.data.contract.TransportReservation
import com.anto426.uniapp.data.observeIn
import com.anto426.uniapp.data.transportContract
import com.anto426.uniapp.feedback.runtime.AppToastSink
import com.anto426.uniapp.feedback.runtime.error
import com.anto426.uniapp.feedback.runtime.success
import com.anto426.uniapp.localization.readAppString
import com.anto426.uniapp.presentation.FeatureLoadState
import com.anto426.uniapp.presentation.onRefreshFailure
import com.anto426.uniapp.presentation.userMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import uniapp.composeapp.generated.resources.*

data class ReservationDetailUiState(
    val reservation: TransportReservation? = null,
    val ticketCode: DecodedCode? = null,
    val loadState: FeatureLoadState = FeatureLoadState.Loading,
    val errorMessage: String? = null,
    val isDeleting: Boolean = false,
    val deleted: Boolean = false,
)

class ReservationDetailViewModel(
    private val reservationId: String,
    private val dataSource: UniGateway,
    private val toastSink: AppToastSink = AppToastSink.None,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(ReservationDetailUiState())
    val uiState: StateFlow<ReservationDetailUiState> = mutableUiState.asStateFlow()

    private val repository = dataSource.asUniRepository(viewModelScope)
    private val sharedData = repository.engine
    private val dataRequests = listOf(UniDatasets.Transport)
    private val dataObservation = sharedData.observeIn(viewModelScope, dataRequests, subscriptions = mutableUiState.subscriptionCount) { snapshot ->
        if (mutableUiState.value.deleted) return@observeIn
        try {
            val reservation = snapshot.transportContract(requireTransport = true)
                .reservations
                .firstOrNull { it.id == reservationId }
            val codeValue = reservation?.ticketNumber?.trim()?.takeIf(String::isNotBlank)
                ?: reservation?.id?.trim()?.takeIf(String::isNotBlank)
            mutableUiState.value = mutableUiState.value.copy(
                reservation = reservation,
                ticketCode = codeValue?.let { DecodedCode(it, CodeFormat.Code128) },
                loadState = if (reservation == null) FeatureLoadState.Empty else FeatureLoadState.Content,
            )
            snapshot.throwIfFailed()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            mutableUiState.value = mutableUiState.value.copy(
                loadState = mutableUiState.value.loadState.onRefreshFailure(),
                errorMessage = error.userMessage { readAppString(Res.string.msg_impossibile_caricare_la_prenotazione) },
            )
        }
    }

    fun refresh(force: Boolean = false) {
        repository.transport.refresh(force)
    }

    fun notifyCopied(label: String) {
        viewModelScope.launch {
            toastSink.success(readAppString(Res.string.ui_tax_pagopa_copied, label))
        }
    }

    fun delete() {
        val current = mutableUiState.value.reservation ?: return
        if (!current.cancellable) return
        viewModelScope.launch {
            mutableUiState.value = mutableUiState.value.copy(isDeleting = true, errorMessage = null)
            try {
                repository.transport.deleteBooking(reservationId)
                mutableUiState.value = mutableUiState.value.copy(
                    isDeleting = false,
                    deleted = true,
                    ticketCode = null,
                )
                toastSink.success(Res.string.msg_transport_booking_cancelled)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                val message = error.userMessage { readAppString(Res.string.msg_impossibile_annullare_la_prenotazione) }
                mutableUiState.value = mutableUiState.value.copy(isDeleting = false)
                toastSink.error(message)
            }
        }
    }
}

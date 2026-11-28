package com.anto426.uniapp.services.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anto426.uniapp.data.UniDatasets
import com.anto426.uniapp.data.UniGateway
import com.anto426.uniapp.data.asUniRepository
import com.anto426.uniapp.data.observeIn
import com.anto426.uniapp.feedback.runtime.AppToastSink
import com.anto426.uniapp.feedback.runtime.error
import com.anto426.uniapp.feedback.runtime.success
import com.anto426.uniapp.localization.readAppString
import com.anto426.uniapp.presentation.FeatureLoadState
import com.anto426.uniapp.presentation.onRefresh
import com.anto426.uniapp.presentation.onRefreshFailure
import com.anto426.uniapp.presentation.userMessage
import com.anto426.unisdk.model.TaxDetail
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uniapp.composeapp.generated.resources.*

data class TaxDetailUiState(
    val detail: TaxDetail? = null,
    val loadState: FeatureLoadState = FeatureLoadState.Loading,
    val errorMessage: String? = null,
    val isLoadingReceipt: Boolean = false,
)

class TaxDetailViewModel(
    private val invoiceId: String,
    private val dataSource: UniGateway,
    private val toastSink: AppToastSink = AppToastSink.None,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(TaxDetailUiState())
    val uiState: StateFlow<TaxDetailUiState> = mutableUiState.asStateFlow()

    private val repository = dataSource.asUniRepository(viewModelScope)
    private val sharedData = repository.engine
    private val request = UniDatasets.taxDetail(invoiceId)
    private val dataRequests = listOf(request)

    private val dataObservation = sharedData.observeIn(
        viewModelScope,
        dataRequests,
        subscriptions = mutableUiState.subscriptionCount,
    ) { snapshot ->
        mutableUiState.update { it.copy(loadState = it.loadState.onRefresh(), errorMessage = null) }
        try {
            val detail = snapshot.require(request)
            mutableUiState.update {
                it.copy(
                    detail = detail,
                    loadState = FeatureLoadState.Content,
                    errorMessage = null,
                )
            }
            snapshot.throwIfFailed()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            mutableUiState.update {
                it.copy(
                    loadState = it.loadState.onRefreshFailure(),
                    errorMessage = error.userMessage { readAppString(Res.string.msg_impossibile_caricare_le_tasse) },
                )
            }
        }
    }

    fun refresh(force: Boolean = false) {
        if (mutableUiState.value.loadState == FeatureLoadState.Error) {
            mutableUiState.update { it.copy(loadState = FeatureLoadState.Loading, errorMessage = null) }
        }
        sharedData.refresh(dataRequests, force)
    }

    fun openReceipt(language: String = "it", onUrlReady: (String) -> Unit) {
        if (mutableUiState.value.isLoadingReceipt) return
        mutableUiState.update { it.copy(isLoadingReceipt = true) }
        viewModelScope.launch {
            try {
                val url = repository.services.loadTaxReceiptUrl(invoiceId, language)
                onUrlReady(url)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                toastSink.error(
                    error.userMessage { readAppString(Res.string.ui_tax_receipt_unavailable) },
                )
            } finally {
                mutableUiState.update { it.copy(isLoadingReceipt = false) }
            }
        }
    }

    fun notifyCopied(label: String) {
        viewModelScope.launch {
            toastSink.success(readAppString(Res.string.ui_tax_pagopa_copied, label))
        }
    }
}

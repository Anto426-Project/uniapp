package com.anto426.uniapp.navigation.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal class ActionSlotHost<T : Any> {
    var current by mutableStateOf<T?>(null)
        private set

    fun register(value: T) {
        current = value
    }

    fun unregister(value: T) {
        if (current === value) current = null
    }
}

internal class NewsDetailActions(
    val onOpenOriginal: (() -> Unit)?,
    val onShare: () -> Unit,
)

internal class ReservationDeleteAction(
    val reservationId: String,
    val enabled: Boolean,
    val onClick: () -> Unit,
)

internal typealias AttendanceScannerActionHost = ActionSlotHost<() -> Unit>
internal typealias ConnectedDevicesActionHost = ActionSlotHost<() -> Unit>
internal typealias NewsDetailActionHost = ActionSlotHost<NewsDetailActions>
internal typealias ReservationDeleteActionHost = ActionSlotHost<ReservationDeleteAction>

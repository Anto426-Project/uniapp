package com.anto426.uniapp.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anto426.liquidmonet.components.buttons.button.LiquidButton
import com.anto426.liquidmonet.components.buttons.button.LiquidButtonSize
import com.anto426.liquidmonet.components.buttons.button.LiquidButtonVariant
import com.anto426.liquidmonet.components.feedback.loading.LiquidLoading
import com.anto426.liquidmonet.components.feedback.loading.LiquidLoadingSize
import com.anto426.liquidmonet.components.selection.switch.LiquidSwitch
import com.anto426.liquidmonet.icons.LiquidIcons
import com.anto426.liquidmonet.theme.LiquidGlassTheme
import com.anto426.uniapp.settings.presentation.SettingsUiState
import com.anto426.uniapp.settings.presentation.TransportNotificationsUiState
import com.anto426.uniapp.ui.components.display.UniInsetGroup
import com.anto426.uniapp.ui.components.display.UniInsetRow
import com.anto426.uniapp.ui.components.layout.UniScreenColumn
import com.anto426.unisdk.model.TransportNotificationPreferences
import org.jetbrains.compose.resources.stringResource
import uniapp.composeapp.generated.resources.*

@Composable
fun PushNotificationsScreen(
    settingsUiState: SettingsUiState,
    transportUiState: TransportNotificationsUiState,
    onAppNotificationsEnabledChange: (Boolean) -> Unit,
    onTransportPreferencesChange: (TransportNotificationPreferences) -> Unit,
    onRetryTransportPreferences: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val glassColors = LiquidGlassTheme.colors

    UniScreenColumn {
        // 1. Notifiche generali dell'app
        UniInsetGroup(
            title = stringResource(Res.string.ui_notifications_general_section),
            entranceOrder = 0,
        ) {
            UniInsetRow(
                title = stringResource(Res.string.ui_push_notifications),
                subtitle = stringResource(Res.string.ui_academic_alerts),
                icon = LiquidIcons.Notifications,
                iconTint = glassColors.warning,
                showDivider = false,
                trailingContent = {
                    LiquidSwitch(
                        checked = settingsUiState.notificationsEnabled,
                        onCheckedChange = onAppNotificationsEnabledChange,
                    )
                },
            )
        }

        // 2. Notifiche trasporti (spostate qui dalla sezione Trasporti)
        UniInsetGroup(
            title = stringResource(Res.string.ui_notifications_transport_section),
            entranceOrder = 1,
        ) {
            when {
                transportUiState.isLoading && transportUiState.preferences == null -> {
                    UniInsetRow(
                        title = stringResource(Res.string.ui_notifications_transport_section),
                        subtitle = stringResource(Res.string.ui_notifications_transport_subtitle),
                        icon = LiquidIcons.Time,
                        iconTint = colorScheme.primary,
                        showDivider = false,
                        trailingContent = {
                            LiquidLoading(size = LiquidLoadingSize.Small)
                        },
                    )
                }

                transportUiState.loadFailed && transportUiState.preferences == null -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        UniInsetRow(
                            title = stringResource(Res.string.ui_notifications_transport_section),
                            subtitle = stringResource(Res.string.ui_notifications_transport_subtitle),
                            icon = LiquidIcons.Time,
                            iconTint = colorScheme.onSurfaceVariant,
                            showDivider = false,
                            trailingContent = {
                                LiquidButton(
                                    text = stringResource(Res.string.ui_retry),
                                    onClick = onRetryTransportPreferences,
                                    variant = LiquidButtonVariant.Secondary,
                                    size = LiquidButtonSize.Small,
                                )
                            },
                        )
                    }
                }

                else -> {
                    val prefs = transportUiState.preferences ?: TransportNotificationPreferences()
                    val subRows = listOf(
                        Triple(stringResource(Res.string.ui_transport_notifications_outcome), prefs.outcome) { v: Boolean ->
                            prefs.copy(outcome = v)
                        },
                        Triple(stringResource(Res.string.ui_transport_notifications_seat), prefs.seatAvailable) { v: Boolean ->
                            prefs.copy(seatAvailable = v)
                        },
                        Triple(stringResource(Res.string.ui_transport_notifications_reminder), prefs.reminder) { v: Boolean ->
                            prefs.copy(reminder = v)
                        },
                        Triple(stringResource(Res.string.ui_transport_notifications_subscriptions), prefs.subscriptions) { v: Boolean ->
                            prefs.copy(subscriptions = v)
                        },
                        Triple(stringResource(Res.string.ui_transport_notifications_notices), prefs.notice) { v: Boolean ->
                            prefs.copy(notice = v)
                        },
                    )

                    UniInsetRow(
                        title = stringResource(Res.string.ui_transport_notifications_master),
                        subtitle = stringResource(Res.string.ui_notifications_transport_subtitle),
                        icon = LiquidIcons.Time,
                        iconTint = colorScheme.primary,
                        showDivider = true,
                        trailingContent = {
                            LiquidSwitch(
                                checked = prefs.enabled,
                                onCheckedChange = { next ->
                                    onTransportPreferencesChange(prefs.copy(enabled = next))
                                },
                            )
                        },
                    )

                    subRows.forEachIndexed { index, (label, checked, mapper) ->
                        UniInsetRow(
                            title = label,
                            icon = LiquidIcons.Notifications,
                            iconTint = if (prefs.enabled) colorScheme.primary else colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            showDivider = index < subRows.lastIndex,
                            trailingContent = {
                                LiquidSwitch(
                                    checked = checked,
                                    enabled = prefs.enabled,
                                    onCheckedChange = { next -> onTransportPreferencesChange(mapper(next)) },
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

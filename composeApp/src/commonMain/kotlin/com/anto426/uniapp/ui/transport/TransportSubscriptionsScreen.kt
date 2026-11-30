package com.anto426.uniapp.ui.transport

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto426.liquidmonet.components.buttons.button.LiquidButton
import com.anto426.liquidmonet.components.buttons.button.LiquidButtonSize
import com.anto426.liquidmonet.components.buttons.button.LiquidButtonVariant
import com.anto426.liquidmonet.components.cards.card.LiquidCard
import com.anto426.liquidmonet.components.display.badge.LiquidBadge
import com.anto426.liquidmonet.components.display.divider.LiquidHorizontalDivider
import com.anto426.uniapp.ui.components.state.UniExpressiveStatusState
import com.anto426.liquidmonet.components.display.iconcontainer.liquidIconContainer
import com.anto426.liquidmonet.components.display.sectionheader.LiquidSectionHeader
import com.anto426.liquidmonet.components.feedback.progressbar.LiquidLinearProgressIndicator
import com.anto426.liquidmonet.components.inputs.textfield.LiquidTextField
import com.anto426.liquidmonet.components.inputs.textfield.LiquidTextFieldType
import com.anto426.liquidmonet.components.selection.select.LiquidSelect
import com.anto426.liquidmonet.components.selection.switch.LiquidSwitch
import com.anto426.liquidmonet.icons.LiquidIcons
import com.anto426.liquidmonet.theme.LiquidGlassTheme
import com.anto426.uniapp.transport.presentation.TransportUiState
import com.anto426.uniapp.ui.components.display.UniNotice
import com.anto426.uniapp.ui.components.layout.UniAnimatedEntrance
import com.anto426.uniapp.ui.components.layout.UniScreenColumn
import com.anto426.unisdk.model.TransportApplication
import com.anto426.unisdk.model.TransportApplicationRouteInput
import com.anto426.unisdk.model.TransportApplicationStatus
import com.anto426.unisdk.model.TransportApplicationSubmission
import com.anto426.unisdk.model.TransportSubscriptionRoute
import com.kyant.shapes.RoundedRectangle
import org.jetbrains.compose.resources.stringResource
import uniapp.composeapp.generated.resources.*

@Composable
fun TransportSubscriptionsScreen(
    uiState: TransportUiState,
    onRequestSubscription: (String) -> Unit,
    onOpenSubscriptionPdf: (subscriptionId: String, title: String) -> Unit,
    onLoadRequirements: () -> Unit,
    onSubmitApplication: (TransportApplicationSubmission) -> Unit,
    onCancelApplication: (String) -> Unit,
) {
    UniScreenColumn {
        TransportSubscriptionsContent(
            uiState = uiState,
            onRequestSubscription = onRequestSubscription,
            onOpenSubscriptionPdf = onOpenSubscriptionPdf,
            onLoadRequirements = onLoadRequirements,
            onSubmitApplication = onSubmitApplication,
            onCancelApplication = onCancelApplication,
        )
    }
}

@Composable
internal fun TransportSubscriptionsContent(
    uiState: TransportUiState,
    onRequestSubscription: (String) -> Unit,
    onOpenSubscriptionPdf: (subscriptionId: String, title: String) -> Unit,
    onLoadRequirements: () -> Unit,
    onSubmitApplication: (TransportApplicationSubmission) -> Unit,
    onCancelApplication: (String) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    var showNewForm by rememberSaveable { mutableStateOf(false) }

    val hasSubscriptions = uiState.subscriptions.isNotEmpty()
    val hasApplicationArea = uiState.currentApplication != null ||
        uiState.canSubmitApplication ||
        uiState.applicationHistory.isNotEmpty()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        if (!hasSubscriptions && !hasApplicationArea) {
            UniExpressiveStatusState(
                title = stringResource(Res.string.ui_transport_subscriptions_empty),
                description = stringResource(Res.string.ui_transport_subscriptions_empty_desc),
                mainIcon = LiquidIcons.Badge,
                inline = true,
            )
            return@Column
        }

        // 1. Abbonamenti attivi e moduli PDF
        if (hasSubscriptions) {
            UniAnimatedEntrance(order = 0) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LiquidSectionHeader(
                        title = stringResource(Res.string.ui_transport_tab_subscriptions),
                    )
                    uiState.subscriptions.forEach { route ->
                        key(route.routeId) {
                            SubscriptionRouteCard(
                                route = route,
                                isRequesting = uiState.requestingSubscriptionRouteId == route.routeId,
                                loadingPdfId = uiState.loadingSubscriptionPdfId,
                                onRequest = { onRequestSubscription(route.routeId) },
                                onOpenPdf = onOpenSubscriptionPdf,
                            )
                        }
                    }
                }
            }
        }

        // 2. Domanda di trasporto (stato attuale + nuova domanda + storico)
        if (hasApplicationArea) {
            UniAnimatedEntrance(order = 1) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val current = uiState.currentApplication
                    if (current != null) {
                        LiquidSectionHeader(title = stringResource(Res.string.ui_transport_application_current))
                        ApplicationCard(
                            application = current,
                            isCancelling = uiState.isCancellingApplication,
                            onCancel = if (current.status == TransportApplicationStatus.SENT || current.status == TransportApplicationStatus.ACCEPTED) {
                                { onCancelApplication(current.number) }
                            } else {
                                null
                            },
                        )
                    } else if (uiState.canSubmitApplication) {
                        LiquidSectionHeader(title = stringResource(Res.string.ui_transport_tab_application))
                    }

                    if (uiState.canSubmitApplication) {
                        if (!showNewForm) {
                            LiquidButton(
                                text = stringResource(Res.string.ui_transport_application_new),
                                onClick = {
                                    showNewForm = true
                                    onLoadRequirements()
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = LiquidIcons.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                variant = LiquidButtonVariant.Primary,
                                size = LiquidButtonSize.Medium,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            val reqs = uiState.requirements
                            if (reqs == null) {
                                LiquidCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedRectangle(22.dp),
                                    contentPadding = PaddingValues(16.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = stringResource(Res.string.ui_loading),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colorScheme.onSurfaceVariant,
                                        )
                                        LiquidLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    }
                                }
                            } else if (!reqs.admitted) {
                                UniNotice(text = reqs.reason ?: stringResource(Res.string.ui_transport_application_not_admitted))
                            } else {
                                var departureLabel by rememberSaveable { mutableStateOf(reqs.municipalities.firstOrNull()?.name.orEmpty()) }
                                var arrivalLabel by rememberSaveable { mutableStateOf(reqs.municipalities.getOrNull(1)?.name.orEmpty()) }
                                var shuttleLabel by rememberSaveable { mutableStateOf(reqs.shuttles.firstOrNull()?.name.orEmpty()) }
                                var notes by rememberSaveable { mutableStateOf("") }
                                var privacyAccepted by rememberSaveable { mutableStateOf(false) }
                                val fieldShape = remember { RoundedRectangle(16.dp) }

                                LiquidCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedRectangle(24.dp),
                                    contentPadding = PaddingValues(18.dp),
                                    border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.14f)),
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = stringResource(Res.string.ui_transport_application_new),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = colorScheme.onSurface,
                                                modifier = Modifier.weight(1f),
                                            )
                                            LiquidButton(
                                                text = stringResource(Res.string.ui_cancel),
                                                onClick = { showNewForm = false },
                                                variant = LiquidButtonVariant.Tonal,
                                                size = LiquidButtonSize.Small,
                                            )
                                        }

                                        if (reqs.municipalities.isNotEmpty()) {
                                            val municipalityLabels = reqs.municipalities.map { it.name }
                                            LiquidSelect(
                                                items = municipalityLabels,
                                                selectedItem = departureLabel.takeIf(String::isNotBlank),
                                                onItemSelected = { departureLabel = it },
                                                label = stringResource(Res.string.ui_transport_application_departure),
                                                leadingIcon = LiquidIcons.ArrowForward,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                            LiquidSelect(
                                                items = municipalityLabels,
                                                selectedItem = arrivalLabel.takeIf(String::isNotBlank),
                                                onItemSelected = { arrivalLabel = it },
                                                label = stringResource(Res.string.ui_transport_application_arrival),
                                                leadingIcon = LiquidIcons.ArrowForward,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }

                                        if (reqs.shuttles.isNotEmpty()) {
                                            LiquidSelect(
                                                items = reqs.shuttles.map { it.name },
                                                selectedItem = shuttleLabel.takeIf(String::isNotBlank),
                                                onItemSelected = { shuttleLabel = it },
                                                label = stringResource(Res.string.ui_transport_application_shuttle),
                                                leadingIcon = LiquidIcons.Time,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }

                                        LiquidTextField(
                                            value = notes,
                                            onValueChange = { notes = it },
                                            type = LiquidTextFieldType.Text,
                                            label = stringResource(Res.string.ui_transport_application_notes),
                                            shape = fieldShape,
                                            modifier = Modifier.fillMaxWidth(),
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Text(
                                                text = stringResource(Res.string.ui_transport_application_privacy),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colorScheme.onSurface,
                                                modifier = Modifier.weight(1f),
                                            )
                                            LiquidSwitch(
                                                checked = privacyAccepted,
                                                onCheckedChange = { privacyAccepted = it },
                                            )
                                        }

                                        val fromId = reqs.municipalities.firstOrNull { it.name == departureLabel }?.id
                                        val toId = reqs.municipalities.firstOrNull { it.name == arrivalLabel }?.id
                                        val shuttleId = reqs.shuttles.firstOrNull { it.name == shuttleLabel }?.id

                                        LiquidButton(
                                            text = stringResource(Res.string.ui_transport_application_submit),
                                            onClick = {
                                                val routes: List<TransportApplicationRouteInput> = if (fromId != null && toId != null) {
                                                    listOf(TransportApplicationRouteInput(fromMunicipalityId = fromId, toMunicipalityId = toId))
                                                } else {
                                                    emptyList()
                                                }
                                                onSubmitApplication(
                                                    TransportApplicationSubmission(
                                                        privacyAccepted = privacyAccepted,
                                                        routes = routes,
                                                        shuttleId = shuttleId ?: 0,
                                                        notes = notes.trim(),
                                                    ),
                                                )
                                                showNewForm = false
                                            },
                                            enabled = privacyAccepted && ((fromId != null && toId != null) || shuttleId != null),
                                            isLoading = uiState.isSubmittingApplication,
                                            variant = LiquidButtonVariant.Primary,
                                            size = LiquidButtonSize.Medium,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (uiState.applicationHistory.isNotEmpty()) {
                        LiquidSectionHeader(title = stringResource(Res.string.ui_transport_application_history))
                        uiState.applicationHistory.forEach { past ->
                            key(past.number) {
                                ApplicationCard(application = past, isCancelling = false, onCancel = null)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubscriptionRouteCard(
    route: TransportSubscriptionRoute,
    isRequesting: Boolean,
    loadingPdfId: String?,
    onRequest: () -> Unit,
    onOpenPdf: (subscriptionId: String, title: String) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val accentColor = if (route.requested || route.subscriptions.isNotEmpty()) {
        colorScheme.primary
    } else {
        colorScheme.secondary
    }
    val routeTitle = "${route.departure} → ${route.arrival}"
    val meta = listOfNotNull(
        route.company?.takeIf(String::isNotBlank),
        route.line?.takeIf(String::isNotBlank),
        route.period?.description?.takeIf(String::isNotBlank),
        route.period?.validUntil?.takeIf(String::isNotBlank),
    ).joinToString(" • ")

    LiquidCard(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer(clip = false),
        shape = RoundedRectangle(22.dp),
        contentPadding = PaddingValues(16.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.14f)),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = LiquidIcons.Badge,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier
                        .align(Alignment.Top)
                        .liquidIconContainer(
                            containerSize = 40.dp,
                            iconSize = 20.dp,
                            containerColor = accentColor.copy(alpha = 0.13f),
                            shape = RoundedRectangle(13.dp),
                        ),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = routeTitle,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                        ),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp,
                        color = colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (!route.requested) {
                LiquidButton(
                    text = stringResource(Res.string.ui_transport_subscription_request),
                    onClick = onRequest,
                    isLoading = isRequesting,
                    variant = LiquidButtonVariant.Primary,
                    size = LiquidButtonSize.Medium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (route.subscriptions.isNotEmpty()) {
                LiquidHorizontalDivider()
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    route.subscriptions.forEachIndexed { index, sub ->
                        key(sub.id) {
                            val subLabel = sub.period.ifBlank { sub.code }
                            val docTitle = listOf(routeTitle, subLabel)
                                .filter(String::isNotBlank)
                                .joinToString(" • ")
                            val isThisLoading = loadingPdfId == sub.id

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedRectangle(14.dp))
                                    .clickable(enabled = loadingPdfId == null, role = Role.Button) {
                                        onOpenPdf(sub.id, docTitle)
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        LiquidBadge(
                                            text = "PDF",
                                            containerColor = colorScheme.primary.copy(alpha = 0.14f),
                                            contentColor = colorScheme.primary,
                                        )
                                        Text(
                                            text = subLabel,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (sub.code.isNotBlank() && sub.code != subLabel) {
                                        Text(
                                            text = sub.code,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = FontFamily.Monospace,
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                LiquidButton(
                                    text = stringResource(Res.string.ui_documents_open),
                                    onClick = { onOpenPdf(sub.id, docTitle) },
                                    isLoading = isThisLoading,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = LiquidIcons.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    },
                                    variant = LiquidButtonVariant.Tonal,
                                    size = LiquidButtonSize.Small,
                                )
                            }

                            if (index < route.subscriptions.lastIndex) {
                                LiquidHorizontalDivider()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ApplicationCard(
    application: TransportApplication,
    isCancelling: Boolean,
    onCancel: (() -> Unit)?,
) {
    val colorScheme = MaterialTheme.colorScheme
    val glassColors = LiquidGlassTheme.colors
    val statusColor = when (application.status) {
        TransportApplicationStatus.ACCEPTED -> glassColors.success
        TransportApplicationStatus.REJECTED -> colorScheme.error
        TransportApplicationStatus.CANCELLED -> colorScheme.onSurfaceVariant
        else -> glassColors.warning
    }

    LiquidCard(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer(clip = false),
        shape = RoundedRectangle(22.dp),
        contentPadding = PaddingValues(16.dp),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.18f)),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = LiquidIcons.Assignment,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.liquidIconContainer(
                        containerSize = 40.dp,
                        iconSize = 20.dp,
                        containerColor = statusColor.copy(alpha = 0.13f),
                        shape = RoundedRectangle(13.dp),
                    ),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "#${application.number}",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 15.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    application.date?.takeIf(String::isNotBlank)?.let { date ->
                        Text(
                            text = date,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
                LiquidBadge(
                    text = application.statusDescription.ifBlank { application.status.name },
                    containerColor = statusColor.copy(alpha = 0.14f),
                    contentColor = statusColor,
                )
            }

            if (application.routes.isNotEmpty()) {
                LiquidHorizontalDivider()
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    application.routes.forEach { r ->
                        val extra = listOfNotNull(
                            r.company?.takeIf(String::isNotBlank),
                            r.line?.takeIf(String::isNotBlank),
                        ).joinToString(" • ")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(statusColor),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${r.departure} → ${r.arrival}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (extra.isNotBlank()) {
                                    Text(
                                        text = extra,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            application.rejectionReason?.takeIf(String::isNotBlank)?.let { reason ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedRectangle(12.dp))
                        .background(colorScheme.error.copy(alpha = 0.08f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.error,
                    )
                }
            }

            application.notes?.takeIf(String::isNotBlank)?.let { notes ->
                Text(
                    text = notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                )
            }

            if (onCancel != null) {
                LiquidButton(
                    text = stringResource(Res.string.ui_transport_application_cancel),
                    onClick = onCancel,
                    isLoading = isCancelling,
                    variant = LiquidButtonVariant.Tonal,
                    size = LiquidButtonSize.Small,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

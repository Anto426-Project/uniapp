package com.anto426.uniapp.ui.transport

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto426.liquidmonet.components.cards.card.LiquidCard
import com.anto426.liquidmonet.components.display.badge.LiquidBadge
import com.anto426.uniapp.ui.components.state.UniExpressiveStatusState
import com.anto426.liquidmonet.components.display.iconcontainer.liquidIconContainer
import com.anto426.liquidmonet.components.display.sectionheader.LiquidSectionHeader
import com.anto426.liquidmonet.icons.LiquidIcons
import com.anto426.uniapp.transport.presentation.TransportUiState
import com.anto426.uniapp.ui.components.layout.UniAnimatedEntrance
import com.anto426.uniapp.ui.components.layout.UniScreenColumn
import com.anto426.uniapp.ui.components.layout.uniListEntranceOrder
import com.anto426.unisdk.model.TransportNotice
import com.kyant.shapes.RoundedRectangle
import org.jetbrains.compose.resources.stringResource
import uniapp.composeapp.generated.resources.*

@Composable
fun TransportNoticesScreen(
    uiState: TransportUiState,
    onOpenNoticeUrl: (url: String, title: String) -> Unit,
) {
    UniScreenColumn {
        TransportNoticesContent(
            uiState = uiState,
            onOpenNoticeUrl = onOpenNoticeUrl,
        )
    }
}

@Composable
internal fun TransportNoticesContent(
    uiState: TransportUiState,
    onOpenNoticeUrl: (url: String, title: String) -> Unit,
) {
    if (uiState.notices.isEmpty()) {
        UniExpressiveStatusState(
            title = stringResource(Res.string.ui_transport_notices_empty),
            description = stringResource(Res.string.ui_transport_notices_empty_desc),
            mainIcon = LiquidIcons.Notifications,
            inline = true,
        )
        return
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        UniAnimatedEntrance(order = 0) {
            LiquidSectionHeader(
                title = stringResource(Res.string.ui_transport_tab_notices),
                subtitle = stringResource(Res.string.ui_transport_notices_row_subtitle),
            )
        }

        uiState.notices.forEachIndexed { index, notice ->
            key("${notice.title}|${notice.date}|${notice.url}|$index") {
                UniAnimatedEntrance(order = uniListEntranceOrder(index, offset = 0)) {
                    TransportNoticeCard(
                        notice = notice,
                        onOpenNoticeUrl = onOpenNoticeUrl,
                    )
                }
            }
        }
    }
}

/**
 * Compact Unified Transport Notice Card — visual sibling of `UniNewsCard` and `DocumentResultCard`.
 */
@Composable
private fun TransportNoticeCard(
    notice: TransportNotice,
    onOpenNoticeUrl: (url: String, title: String) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val url = notice.url?.trim()?.takeIf(String::isNotBlank)
    val isPdf = url?.contains(".pdf", ignoreCase = true) == true
    val accentColor = if (isPdf) colorScheme.primary else colorScheme.tertiary
    val icon = if (isPdf) LiquidIcons.Assignment else LiquidIcons.Notifications
    val badgeText = if (isPdf) "PDF" else stringResource(Res.string.ui_transport_tab_notices)
    val dateLabel = notice.date?.trim()?.takeIf(String::isNotBlank)

    LiquidCard(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer(clip = false)
            .semantics(mergeDescendants = true) {},
        shape = RoundedRectangle(22.dp),
        contentPadding = PaddingValues(14.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.14f)),
        onClick = url?.let { targetUrl -> { onOpenNoticeUrl(targetUrl, notice.title) } },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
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
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LiquidBadge(
                        text = badgeText,
                        containerColor = accentColor.copy(alpha = 0.14f),
                        contentColor = accentColor,
                    )
                    if (dateLabel != null) {
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Text(
                    text = notice.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                    ),
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                    color = colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (url != null) {
                Icon(
                    imageVector = LiquidIcons.ChevronRight,
                    contentDescription = stringResource(Res.string.ui_documents_open),
                    tint = colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

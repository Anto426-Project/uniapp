package com.anto426.uniapp.ui.services

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto426.liquidmonet.components.buttons.button.LiquidButton
import com.anto426.liquidmonet.components.buttons.button.LiquidButtonSize
import com.anto426.liquidmonet.components.buttons.button.LiquidButtonVariant
import com.anto426.liquidmonet.components.display.badge.LiquidBadge
import com.anto426.liquidmonet.components.display.sectionheader.LiquidSectionHeader
import com.anto426.liquidmonet.icons.LiquidIcons
import com.anto426.liquidmonet.theme.LiquidGlassTheme
import com.anto426.uniapp.services.presentation.formatTaxCurrencyLabel
import com.anto426.uniapp.ui.components.cards.UniHeroFlipTrigger
import com.anto426.uniapp.ui.components.cards.UniHeroGlassCard
import com.anto426.uniapp.ui.components.display.UniInsetGroup
import com.anto426.uniapp.ui.components.display.UniInsetRow
import com.anto426.uniapp.ui.components.display.UniNotice
import com.anto426.uniapp.ui.components.layout.UniAnimatedEntrance
import com.anto426.uniapp.ui.components.layout.UniScreenColumn
import com.anto426.uniapp.ui.didactics.components.AcademicBadgeQr
import com.anto426.uniapp.ui.didactics.components.UniAppBrandLogo
import com.anto426.unisdk.model.TaxDetail
import com.kyant.shapes.Capsule
import org.jetbrains.compose.resources.stringResource
import uniapp.composeapp.generated.resources.*

private data class TaxDetailRowSpec(
    val title: String,
    val value: String,
    val icon: ImageVector,
    val tint: Color,
    val copyable: Boolean = false,
)

@Suppress("DEPRECATION")
@Composable
fun TaxDetailScreen(
    detail: TaxDetail,
    isLoadingReceipt: Boolean,
    onOpenPagoPaCheckout: (String) -> Unit,
    onDownloadReceipt: () -> Unit,
    onCopied: (String) -> Unit,
    topBarTitle: String = "",
) {
    val colorScheme = MaterialTheme.colorScheme
    val glassColors = LiquidGlassTheme.colors
    val clipboard = LocalClipboardManager.current
    val copyLabel = stringResource(Res.string.ui_tax_pagopa_copy)

    val canPayOnline = !detail.paid && !detail.pagoPa?.checkoutUrl.isNullOrBlank()
    val pagoPaCheckoutUrl = detail.pagoPa?.checkoutUrl
    val qrValue = detail.pagoPa?.qrCode?.trim()?.takeIf(String::isNotBlank)
    val hasQr = qrValue != null

    val detailRows = buildList {
        detail.academicYear?.let { year ->
            add(
                TaxDetailRowSpec(
                    title = stringResource(Res.string.ui_tax_academic_year, "").trim().ifBlank { "Anno accademico" },
                    value = "$year/${year + 1}",
                    icon = LiquidIcons.MenuBook,
                    tint = colorScheme.primary,
                ),
            )
        }
        if (detail.paid) {
            detail.payment?.date?.takeIf(String::isNotBlank)?.let {
                add(TaxDetailRowSpec(stringResource(Res.string.ui_tax_payment_date), it, LiquidIcons.Calendar, glassColors.success))
            }
            detail.payment?.method?.takeIf(String::isNotBlank)?.let {
                add(TaxDetailRowSpec(stringResource(Res.string.ui_tax_payment_method), it, LiquidIcons.CreditCard, glassColors.success))
            }
            detail.payment?.creditDate?.takeIf(String::isNotBlank)?.let {
                add(TaxDetailRowSpec(stringResource(Res.string.ui_tax_payment_credit_date), it, LiquidIcons.Check, colorScheme.primary))
            }
            detail.payment?.receiptId?.takeIf(String::isNotBlank)?.let {
                add(TaxDetailRowSpec(stringResource(Res.string.ui_tax_payment_receipt_id), it, LiquidIcons.Badge, colorScheme.secondary, copyable = true))
            }
        } else {
            detail.expirationDate?.takeIf(String::isNotBlank)?.let {
                add(
                    TaxDetailRowSpec(
                        title = stringResource(Res.string.ui_taxes_due_on, "").trim().ifBlank { "Scadenza" },
                        value = it,
                        icon = LiquidIcons.Calendar,
                        tint = glassColors.warning,
                    ),
                )
            }
        }
        detail.pagoPa?.let { pagoPa ->
            pagoPa.noticeCode?.takeIf(String::isNotBlank)?.let {
                add(TaxDetailRowSpec(stringResource(Res.string.ui_tax_pagopa_notice_code), it, LiquidIcons.QrCode, colorScheme.primary, copyable = true))
            }
            pagoPa.creditorTaxCode?.takeIf(String::isNotBlank)?.let {
                add(TaxDetailRowSpec(stringResource(Res.string.ui_tax_pagopa_creditor_code), it, LiquidIcons.Badge, colorScheme.secondary, copyable = true))
            }
            pagoPa.iuv?.takeIf(String::isNotBlank)?.let {
                add(TaxDetailRowSpec(stringResource(Res.string.ui_tax_pagopa_iuv), it, LiquidIcons.Assignment, colorScheme.tertiary, copyable = true))
            }
        }
    }

    UniScreenColumn {
        // 1. Clean Hero Invoice Pass with 3D Flip (exact same design language as Transport Ticket)
        UniAnimatedEntrance(order = 0) {
            UniHeroGlassCard(
                height = if (hasQr) 370.dp else 290.dp,
                flipTrigger = if (hasQr) UniHeroFlipTrigger.CLICK else UniHeroFlipTrigger.MANUAL,
                frontContent = {
                    TaxHeroFrontFace(
                        detail = detail,
                        hasQr = hasQr,
                    )
                },
                backContent = if (hasQr) {
                    {
                        TaxHeroBackFace(
                            detail = detail,
                            qrValue = qrValue,
                        )
                    }
                } else {
                    null
                },
            )
        }

        // 2. Primary Action Button (outside the flippable pass so tapping never flips the card)
        if (canPayOnline || detail.receiptAvailable) {
            UniAnimatedEntrance(order = 1) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (canPayOnline && !pagoPaCheckoutUrl.isNullOrBlank()) {
                        LiquidButton(
                            text = stringResource(Res.string.ui_tax_pagopa_pay_online),
                            onClick = { onOpenPagoPaCheckout(pagoPaCheckoutUrl) },
                            leadingIcon = {
                                Icon(
                                    imageVector = LiquidIcons.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            variant = LiquidButtonVariant.Primary,
                            size = LiquidButtonSize.Medium,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        )
                    }
                    if (detail.receiptAvailable) {
                        LiquidButton(
                            text = stringResource(Res.string.ui_tax_download_receipt),
                            onClick = onDownloadReceipt,
                            isLoading = isLoadingReceipt,
                            leadingIcon = {
                                Icon(
                                    imageVector = LiquidIcons.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            variant = if (canPayOnline) LiquidButtonVariant.Tonal else LiquidButtonVariant.Primary,
                            size = LiquidButtonSize.Medium,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        )
                    }
                }
            }
        }

        // 3. Single Clean Details Group (mirroring ReservationDetailScreen)
        if (detailRows.isNotEmpty()) {
            UniAnimatedEntrance(order = 2) {
                LiquidSectionHeader(
                    title = stringResource(
                        if (detail.paid) Res.string.ui_tax_payment_info_title else Res.string.ui_tax_pagopa_header,
                    ),
                )
            }

            UniInsetGroup(entranceOrder = 3) {
                detailRows.forEachIndexed { index, row ->
                    UniInsetRow(
                        title = row.title,
                        subtitle = row.value,
                        icon = row.icon,
                        iconTint = row.tint,
                        subtitleMaxLines = 2,
                        showDivider = index < detailRows.lastIndex,
                        onClick = if (row.copyable) {
                            {
                                clipboard.setText(AnnotatedString(row.value))
                                onCopied(row.title)
                            }
                        } else {
                            null
                        },
                        trailingContent = if (row.copyable) {
                            {
                                LiquidBadge(
                                    text = copyLabel,
                                    containerColor = row.tint.copy(alpha = 0.14f),
                                    contentColor = row.tint,
                                )
                            }
                        } else {
                            null
                        },
                    )
                }
            }
        }

        // 4. Optional Notes
        listOfNotNull(
            detail.notes?.takeIf(String::isNotBlank),
            detail.additionalInfo?.takeIf(String::isNotBlank),
        ).takeIf { it.isNotEmpty() }?.let { notes ->
            UniAnimatedEntrance(order = 4) {
                UniNotice(text = notes.joinToString("\n"))
            }
        }
    }
}

@Composable
private fun TaxHeroFrontFace(
    detail: TaxDetail,
    hasQr: Boolean,
) {
    val colorScheme = MaterialTheme.colorScheme
    val statusLabel = stringResource(
        if (detail.paid) Res.string.ui_paid_section else Res.string.ui_pending_section,
    )
    val secondaryDateLine = if (detail.paid && !detail.payment?.date.isNullOrBlank()) {
        detail.payment?.date.orEmpty()
    } else {
        detail.expirationDate?.takeIf(String::isNotBlank)?.let { due ->
            stringResource(Res.string.ui_taxes_due_on, due)
        }.orEmpty()
    }
    val academicYearLine = detail.academicYear?.let { year ->
        stringResource(Res.string.ui_tax_academic_year, "$year/${year + 1}")
    }.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Top Header (matches ReservationHeroHeader)
        TaxHeroHeader(
            brandTitle = if (detail.pagoPa != null) "pagoPA" else stringResource(Res.string.nav_route_taxes_title),
            badgeText = statusLabel.uppercase(),
            subtitle = stringResource(Res.string.ui_tax_invoice_id, detail.invoiceId),
            pillIcon = if (hasQr) LiquidIcons.QrCode else null,
            pillIconDescription = stringResource(Res.string.ui_qr_code),
            pillText = if (hasQr) stringResource(Res.string.ui_transport_quick_qr) else null,
        )

        // Center Content (flat tonal emblem + focal amount + status badge — identical rhythm to Transport)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(colorScheme.primary.copy(alpha = 0.14f), CircleShape)
                    .border(1.dp, colorScheme.primary.copy(alpha = 0.24f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (detail.paid) LiquidIcons.Check else LiquidIcons.CreditCard,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(34.dp),
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = formatTaxCurrencyLabel(detail.amount.orEmpty()),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 32.sp,
                        fontFeatureSettings = "tnum",
                    ),
                    fontWeight = FontWeight.Black,
                    color = colorScheme.onSurface,
                    letterSpacing = (-0.6).sp,
                    maxLines = 1,
                )
                if (secondaryDateLine.isNotBlank()) {
                    Text(
                        text = secondaryDateLine,
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            LiquidBadge(
                text = statusLabel,
                containerColor = colorScheme.primary.copy(alpha = 0.14f),
                contentColor = colorScheme.primary,
            )

            if (academicYearLine.isNotBlank()) {
                Text(
                    text = academicYearLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Bottom Tap to Flip Hint (only when pagoPA QR is present)
        if (hasQr) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = LiquidIcons.Refresh,
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(Res.string.ui_badge_tap_to_flip_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TaxHeroBackFace(
    detail: TaxDetail,
    qrValue: String,
) {
    val colorScheme = MaterialTheme.colorScheme
    val noticeCode = detail.pagoPa?.noticeCode?.trim().orEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Top Header (matches ReservationHeroBackFace)
        TaxHeroHeader(
            brandTitle = "pagoPA",
            badgeText = stringResource(Res.string.ui_transport_quick_qr),
            subtitle = stringResource(Res.string.ui_tax_pagopa_qr_caption),
            pillIcon = LiquidIcons.Info,
            pillIconDescription = stringResource(Res.string.ui_info),
            pillText = stringResource(Res.string.ui_transport_quick_front),
        )

        // Center: Clean 156dp Artistic QR + Monospace Notice Code (identical proportion to Transport)
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AcademicBadgeQr(
                value = qrValue,
                modifier = Modifier.size(156.dp),
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (noticeCode.isNotBlank()) {
                    Text(
                        text = noticeCode,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = colorScheme.onSurface,
                        letterSpacing = 1.2.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = formatTaxCurrencyLabel(detail.amount.orEmpty()),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Medium,
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }

        // Bottom: Flip back note
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = LiquidIcons.Check,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(Res.string.ui_transport_tap_return_front),
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurface.copy(alpha = 0.78f),
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TaxHeroHeader(
    brandTitle: String,
    badgeText: String,
    subtitle: String,
    pillIcon: ImageVector?,
    pillIconDescription: String,
    pillText: String?,
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        ) {
            UniAppBrandLogo(modifier = Modifier.size(34.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = brandTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                        letterSpacing = (-0.2).sp,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.primary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.80f),
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (pillIcon != null && !pillText.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(Capsule())
                    .background(color = colorScheme.primary.copy(alpha = 0.12f))
                    .border(
                        width = 1.dp,
                        color = colorScheme.primary.copy(alpha = 0.22f),
                        shape = Capsule(),
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = pillIcon,
                        contentDescription = pillIconDescription,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = pillText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.primary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

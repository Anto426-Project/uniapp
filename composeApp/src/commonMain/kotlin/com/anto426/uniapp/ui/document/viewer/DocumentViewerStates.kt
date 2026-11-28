package com.anto426.uniapp.ui.document.viewer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto426.liquidmonet.components.buttons.button.LiquidButton
import com.anto426.liquidmonet.components.buttons.button.LiquidButtonSize
import com.anto426.liquidmonet.components.buttons.button.LiquidButtonVariant
import com.anto426.liquidmonet.components.buttons.iconbutton.LiquidIconButton
import com.anto426.liquidmonet.components.buttons.iconbutton.LiquidIconButtonVariant
import com.anto426.liquidmonet.components.cards.card.LiquidCard
import com.anto426.liquidmonet.components.display.iconcontainer.liquidIconContainer
import com.anto426.liquidmonet.components.feedback.loading.LiquidLoading
import com.anto426.liquidmonet.components.feedback.loading.LiquidLoadingSize
import com.anto426.liquidmonet.components.feedback.loading.LiquidLoadingStyle
import com.anto426.liquidmonet.components.feedback.progressbar.LiquidLinearProgressIndicator
import com.anto426.liquidmonet.components.inputs.textfield.LiquidTextField
import com.anto426.liquidmonet.components.inputs.textfield.LiquidTextFieldType
import com.anto426.liquidmonet.glass.LiquidGlass
import com.anto426.liquidmonet.glass.LiquidGlassBackdropPolicy
import com.anto426.liquidmonet.icons.LiquidIcons
import com.anto426.uniapp.ui.components.display.UniBlockDefaults
import com.anto426.uniapp.ui.components.state.UniExpressiveStatusState
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import org.jetbrains.compose.resources.stringResource
import uniapp.composeapp.generated.resources.*

/**
 * Unified Apple QuickLook-style translucent LiquidGlass top bar shared across the reader,
 * WebView fallback, iOS WKWebView, and loading/error/password states.
 */
@Composable
internal fun DocumentViewerFloatingHeader(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    backdropState: Backdrop? = null,
    trailingIcon: ImageVector? = null,
    trailingContentDescription: String? = null,
    onTrailingClick: (() -> Unit)? = null,
    trailingActions: (@Composable RowScope.() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val barShape = remember { Capsule() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        LiquidGlass(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            backdrop = backdropState ?: emptyBackdrop(),
            backdropPolicy = if (backdropState != null) {
                LiquidGlassBackdropPolicy.ExplicitFirst
            } else {
                LiquidGlassBackdropPolicy.SceneFirst
            },
            shape = barShape,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                LiquidIconButton(
                    icon = LiquidIcons.ArrowBack,
                    onClick = onBack,
                    size = 44.dp,
                    iconSize = 20.dp,
                    variant = LiquidIconButtonVariant.Ghost,
                    contentDescription = stringResource(Res.string.ui_ticket_close),
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = title.ifBlank { stringResource(Res.string.nav_route_documents_title) },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.15).sp,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (trailingActions != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp),
                        content = trailingActions,
                    )
                } else if (trailingIcon != null && onTrailingClick != null) {
                    LiquidIconButton(
                        icon = trailingIcon,
                        onClick = onTrailingClick,
                        size = 44.dp,
                        iconSize = 20.dp,
                        variant = LiquidIconButtonVariant.Ghost,
                        contentDescription = trailingContentDescription,
                    )
                }
            }
        }
    }
}

/**
 * Calm Liquid Monet loading state while downloading and opening a document.
 */
@Composable
internal fun DocumentViewerLoadingView(
    title: String,
    progress: Float?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val cardShape = remember { RoundedRectangle(UniBlockDefaults.HeroCornerRadius) }

    Box(modifier = modifier.fillMaxSize()) {
        DocumentViewerFloatingHeader(
            title = title,
            onBack = onBack,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            LiquidCard(
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth(),
                shape = cardShape,
                contentPadding = PaddingValues(24.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    LiquidLoading(
                        style = LiquidLoadingStyle.Dots,
                        size = LiquidLoadingSize.Large,
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.ui_document_viewer_loading),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        if (title.isNotBlank()) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (progress != null) {
                        LiquidLinearProgressIndicator(
                            progress = progress.coerceIn(0f, 1f),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Edge-to-edge, IME-aware password unlock view for encrypted documents.
 */
@Composable
internal fun DocumentViewerPasswordView(
    title: String,
    wrongPassword: Boolean,
    onBack: () -> Unit,
    onUnlock: (String) -> Unit,
    onOpenExternally: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    var password by remember { mutableStateOf("") }
    val cardShape = remember { RoundedRectangle(UniBlockDefaults.HeroCornerRadius) }
    val iconShape = remember { RoundedRectangle(16.dp) }
    val fieldShape = remember { RoundedRectangle(16.dp) }

    Box(modifier = modifier.fillMaxSize()) {
        DocumentViewerFloatingHeader(
            title = title,
            onBack = onBack,
            trailingIcon = LiquidIcons.OpenInNew,
            trailingContentDescription = stringResource(Res.string.ui_document_viewer_open_external),
            onTrailingClick = onOpenExternally,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 84.dp),
            contentAlignment = Alignment.Center,
        ) {
            LiquidCard(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth(),
                shape = cardShape,
                contentPadding = PaddingValues(24.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Icon(
                        imageVector = LiquidIcons.Lock,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.liquidIconContainer(
                            containerSize = 52.dp,
                            iconSize = 24.dp,
                            containerColor = colorScheme.primary.copy(alpha = 0.14f),
                            shape = iconShape,
                        ),
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.ui_document_viewer_password_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        if (title.isNotBlank()) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    LiquidTextField(
                        value = password,
                        onValueChange = { password = it },
                        type = LiquidTextFieldType.Password,
                        label = stringResource(Res.string.ui_document_viewer_password_hint),
                        placeholder = stringResource(Res.string.ui_document_viewer_password_hint),
                        leadingIcon = LiquidIcons.Lock,
                        shape = fieldShape,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { if (password.isNotEmpty()) onUnlock(password) },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (wrongPassword) {
                        Text(
                            text = stringResource(Res.string.ui_document_viewer_password_wrong),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = colorScheme.error,
                            textAlign = TextAlign.Center,
                        )
                    }

                    LiquidButton(
                        text = stringResource(Res.string.ui_document_viewer_unlock),
                        onClick = { if (password.isNotEmpty()) onUnlock(password) },
                        enabled = password.isNotEmpty(),
                        variant = LiquidButtonVariant.Primary,
                        size = LiquidButtonSize.Medium,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/**
 * Clean recovery screen when a document fails to load or has an untrusted origin.
 */
@Composable
internal fun DocumentViewerErrorView(
    title: String,
    description: String,
    onBack: () -> Unit,
    onRetry: (() -> Unit)? = null,
    onOpenExternally: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        DocumentViewerFloatingHeader(
            title = title,
            onBack = onBack,
            trailingIcon = if (onOpenExternally != null) LiquidIcons.OpenInNew else null,
            trailingContentDescription = stringResource(Res.string.ui_document_viewer_open_external),
            onTrailingClick = onOpenExternally,
            modifier = Modifier.align(Alignment.TopCenter),
        )

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 400.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            UniExpressiveStatusState(
                isError = true,
                title = stringResource(Res.string.ui_document_viewer_error),
                description = description,
                actionLabel = if (onRetry != null) stringResource(Res.string.ui_retry) else null,
                onActionClick = onRetry,
                inline = true,
                mainIcon = LiquidIcons.Warning,
            )

            if (onOpenExternally != null) {
                LiquidButton(
                    text = stringResource(Res.string.ui_document_viewer_open_external),
                    onClick = onOpenExternally,
                    variant = LiquidButtonVariant.Tonal,
                    size = LiquidButtonSize.Medium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

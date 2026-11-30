package com.anto426.uniapp.ui.components.state

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.anto426.liquidmonet.components.feedback.loading.LiquidLoading
import com.anto426.liquidmonet.components.feedback.loading.LiquidLoadingSize
import com.anto426.liquidmonet.components.feedback.loading.LiquidLoadingStyle
import com.anto426.liquidmonet.components.feedback.progressbar.LiquidLinearProgressIndicator
import com.anto426.uniapp.ui.components.layout.LocalUniScreenPadding
import org.jetbrains.compose.resources.stringResource
import uniapp.composeapp.generated.resources.Res
import uniapp.composeapp.generated.resources.ui_loading

/** Single application-wide loader used by every full-content loading state. */
@Composable
fun AppLoadingState(
    modifier: Modifier = Modifier,
    message: String? = null,
    subtitle: String? = null,
    progress: Float? = null,
) {
    val colorScheme = MaterialTheme.colorScheme
    val resolvedMessage = message?.takeIf(String::isNotBlank) ?: stringResource(Res.string.ui_loading)

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(LocalUniScreenPadding.current),
        contentAlignment = Alignment.Center,
    ) {
        if (subtitle.isNullOrBlank() && progress == null) {
            LiquidLoading(
                style = LiquidLoadingStyle.Dots,
                size = LiquidLoadingSize.Large,
                message = resolvedMessage,
            )
        } else {
            Column(
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LiquidLoading(
                    style = LiquidLoadingStyle.Dots,
                    size = LiquidLoadingSize.Large,
                    message = resolvedMessage,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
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

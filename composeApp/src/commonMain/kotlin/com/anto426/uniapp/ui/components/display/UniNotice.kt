package com.anto426.uniapp.ui.components.display

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.anto426.liquidmonet.components.feedback.banner.LiquidBanner
import com.anto426.liquidmonet.components.feedback.banner.LiquidBannerTone

enum class UniNoticeTone {
    Info,
    Primary,
    Success,
    Warning,
    Error,
}

@Composable
fun UniNotice(
    text: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector? = null,
    tone: UniNoticeTone = UniNoticeTone.Info,
) {
    val bannerTone = when (tone) {
        UniNoticeTone.Info, UniNoticeTone.Primary -> LiquidBannerTone.Info
        UniNoticeTone.Success -> LiquidBannerTone.Success
        UniNoticeTone.Warning -> LiquidBannerTone.Warning
        UniNoticeTone.Error -> LiquidBannerTone.Error
    }
    val resolvedTitle = title?.takeIf(String::isNotBlank) ?: text
    val resolvedMessage = if (!title.isNullOrBlank()) text.takeIf(String::isNotBlank) else null

    LiquidBanner(
        title = resolvedTitle,
        message = resolvedMessage,
        modifier = modifier,
        tone = bannerTone,
        icon = icon,
    )
}

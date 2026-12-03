package com.anto426.uniapp.ui.farewell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto426.liquidmonet.components.buttons.button.LiquidButton
import com.anto426.liquidmonet.components.buttons.button.LiquidButtonVariant
import com.anto426.liquidmonet.components.cards.card.LiquidCard
import com.anto426.liquidmonet.components.display.avatar.LiquidAvatar
import com.anto426.liquidmonet.components.display.badge.LiquidBadge
import com.anto426.liquidmonet.components.display.divider.LiquidHorizontalDivider
import com.anto426.liquidmonet.icons.LiquidIcons
import com.anto426.uniapp.platform.AppUninstaller
import com.anto426.uniapp.platform.rememberAppUninstaller
import com.kyant.shapes.RoundedRectangle
import org.jetbrains.compose.resources.stringResource
import uniapp.composeapp.generated.resources.Res
import uniapp.composeapp.generated.resources.ui_app_name
import uniapp.composeapp.generated.resources.ui_farewell_badge
import uniapp.composeapp.generated.resources.ui_farewell_body_primary
import uniapp.composeapp.generated.resources.ui_farewell_body_secondary
import uniapp.composeapp.generated.resources.ui_farewell_footer
import uniapp.composeapp.generated.resources.ui_farewell_ios_uninstall_hint
import uniapp.composeapp.generated.resources.ui_farewell_open_settings_button
import uniapp.composeapp.generated.resources.ui_farewell_subtitle
import uniapp.composeapp.generated.resources.ui_farewell_title
import uniapp.composeapp.generated.resources.ui_farewell_uninstall_button
import uniapp.composeapp.generated.resources.ui_farewell_uninstall_manual_hint

/**
 * Single-screen farewell view shown in the temporary sunset update.
 * Keeps the existing app codebase intact while thanking users and letting them uninstall UniApp.
 */
@Composable
internal fun AppFarewellScreen(
    uninstaller: AppUninstaller = rememberAppUninstaller(),
) {
    val colorScheme = MaterialTheme.colorScheme
    var uninstallFailed by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 28.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LiquidAvatar(
                        size = 80.dp,
                        icon = LiquidIcons.Sparkles,
                    )

                    LiquidBadge(
                        text = stringResource(Res.string.ui_farewell_badge),
                        containerColor = colorScheme.primaryContainer.copy(alpha = 0.65f),
                        contentColor = colorScheme.primary,
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.ui_farewell_title),
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = (-0.8).sp,
                                fontSize = 30.sp,
                            ),
                            color = colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )

                        Text(
                            text = stringResource(Res.string.ui_farewell_subtitle),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = colorScheme.primary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                LiquidCard(
                    shape = RoundedRectangle(28.dp),
                    contentPadding = PaddingValues(24.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.ui_farewell_body_primary),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                lineHeight = 24.sp,
                            ),
                            color = colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Text(
                            text = stringResource(Res.string.ui_farewell_body_secondary),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                lineHeight = 21.sp,
                            ),
                            color = colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        LiquidHorizontalDivider(
                            color = colorScheme.onSurface.copy(alpha = 0.08f),
                        )

                        if (uninstaller.supportsDirectUninstall) {
                            LiquidButton(
                                text = stringResource(Res.string.ui_farewell_uninstall_button),
                                onClick = {
                                    uninstallFailed = !uninstaller.requestUninstall()
                                },
                                containerColor = colorScheme.errorContainer,
                                contentColor = colorScheme.onErrorContainer,
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 15.dp),
                                modifier = Modifier.fillMaxWidth(),
                                leadingIcon = {
                                    Icon(
                                        imageVector = LiquidIcons.Delete,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                            )

                            if (uninstallFailed) {
                                Text(
                                    text = stringResource(Res.string.ui_farewell_uninstall_manual_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        } else {
                            Text(
                                text = stringResource(Res.string.ui_farewell_ios_uninstall_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            LiquidButton(
                                text = stringResource(Res.string.ui_farewell_open_settings_button),
                                onClick = { uninstaller.requestUninstall() },
                                variant = LiquidButtonVariant.Tonal,
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                                modifier = Modifier.fillMaxWidth(),
                                leadingIcon = {
                                    Icon(
                                        imageVector = LiquidIcons.Settings,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                            )
                        }
                    }
                }

                Text(
                    text = "${stringResource(Res.string.ui_app_name)} • ${stringResource(Res.string.ui_farewell_footer)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

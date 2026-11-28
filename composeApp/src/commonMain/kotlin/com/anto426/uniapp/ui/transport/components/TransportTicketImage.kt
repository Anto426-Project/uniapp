package com.anto426.uniapp.ui.transport.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto426.uniapp.codes.CodeFormat
import com.anto426.uniapp.codes.CodeGenerator
import com.anto426.uniapp.codes.DecodedCode
import com.anto426.uniapp.codes.QrCodeStyle
import com.anto426.uniapp.ui.didactics.components.UniThemedBarcodePlate
import com.anto426.uniapp.ui.didactics.components.rememberUniQrThemePalette
import com.kyant.shapes.RoundedRectangle
import org.jetbrains.compose.resources.stringResource
import uniapp.composeapp.generated.resources.*

@Composable
internal fun TicketCodeImage(code: DecodedCode?, modifier: Modifier = Modifier) {
    val qrPalette = rememberUniQrThemePalette()
    val painter = remember(code, qrPalette) {
        code?.let {
            runCatching {
                if (it.format == CodeFormat.Qr && it.canRegenerate) {
                    CodeGenerator().qrCode(
                        value = it.value,
                        style = QrCodeStyle.Artistic,
                        moduleColor = qrPalette.module,
                        accentColor = qrPalette.accent,
                        backgroundColor = qrPalette.plate,
                    )
                } else {
                    CodeGenerator().generate(
                        code = it,
                        moduleColor = qrPalette.module,
                        accentColor = qrPalette.accent,
                        backgroundColor = qrPalette.plate,
                    )
                }
            }.getOrNull()
        }
    }

    if (painter != null && code != null && code.format != CodeFormat.Qr) {
        UniThemedBarcodePlate(
            codeValue = code.value,
            painter = painter,
            contentDescription = stringResource(Res.string.ui_ticket_digital_code),
            qrPalette = qrPalette,
            modifier = modifier,
            codeLetterSpacing = 1.5.sp,
        )
        return
    }

    Box(
        modifier = modifier
            .clip(RoundedRectangle(24.dp))
            .background(qrPalette.plate)
            .padding(6.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (painter != null && code != null) {
            Image(
                painter = painter,
                contentDescription = stringResource(Res.string.ui_ticket_digital_code),
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = stringResource(Res.string.ui_ticket_use_original),
                modifier = Modifier.padding(12.dp),
                color = qrPalette.module,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

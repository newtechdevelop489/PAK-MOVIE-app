package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.ZpwTheme

/**
 * Original custom-drawn ZINDAPAKWATCH emblem:
 * Precision obsidian aperture frame housing a faceted emerald-and-silver Z-ribbon
 * integrated with an emerald cinema play prism.
 */
@Composable
fun ZpwLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp
) {
    val colors = ZpwTheme.colors
    val logoDescription = stringResource(R.string.cd_brand_logo)

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = logoDescription }
    ) {
        val w = this.size.width
        val h = this.size.height
        val strokeWidth = w * 0.055f

        drawRoundRect(
            color = colors.secondarySurface,
            topLeft = Offset(w * 0.04f, h * 0.04f),
            size = Size(w * 0.92f, h * 0.92f),
            cornerRadius = CornerRadius(w * 0.24f, w * 0.24f)
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(colors.emerald, colors.primaryText.copy(alpha = 0.55f), colors.emerald)
            ),
            topLeft = Offset(w * 0.04f, h * 0.04f),
            size = Size(w * 0.92f, h * 0.92f),
            cornerRadius = CornerRadius(w * 0.24f, w * 0.24f),
            style = Stroke(width = strokeWidth)
        )

        val zPath = Path().apply {
            moveTo(w * 0.24f, h * 0.28f)
            lineTo(w * 0.68f, h * 0.28f)
            lineTo(w * 0.30f, h * 0.72f)
            lineTo(w * 0.76f, h * 0.72f)
        }
        drawPath(
            path = zPath,
            brush = Brush.linearGradient(
                colors = listOf(colors.primaryText, colors.emeraldGlow),
                start = Offset(w * 0.24f, h * 0.28f),
                end = Offset(w * 0.76f, h * 0.72f)
            ),
            style = Stroke(
                width = w * 0.115f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        val playPrism = Path().apply {
            moveTo(w * 0.62f, h * 0.40f)
            lineTo(w * 0.80f, h * 0.50f)
            lineTo(w * 0.62f, h * 0.60f)
            close()
        }
        drawPath(
            path = playPrism,
            color = colors.emerald
        )
    }
}

@Composable
fun ZpwWordmark(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 18.sp,
    compact: Boolean = false
) {
    val colors = ZpwTheme.colors
    val wordmark = buildAnnotatedString {
        withStyle(SpanStyle(color = colors.primaryText)) {
            append("ZINDA")
        }
        withStyle(SpanStyle(color = colors.emerald)) {
            append("PAK")
        }
        withStyle(SpanStyle(color = colors.primaryText)) {
            append("WATCH")
        }
    }

    Text(
        text = wordmark,
        modifier = modifier,
        fontFamily = PlusJakartaSansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = fontSize,
        letterSpacing = if (compact) 1.3.sp else 2.0.sp,
        maxLines = 1
    )
}

@Composable
fun ZpwLogoLockup(
    modifier: Modifier = Modifier,
    markSize: Dp = 36.dp,
    fontSize: TextUnit = 17.sp,
    showTagline: Boolean = false,
    compact: Boolean = false
) {
    val colors = ZpwTheme.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ZpwLogoMark(size = markSize)
        Spacer(modifier = Modifier.width(10.dp))
        Column(verticalArrangement = Arrangement.Center) {
            ZpwWordmark(fontSize = fontSize, compact = compact)
            if (showTagline) {
                Text(
                    text = stringResource(R.string.brand_tagline),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    letterSpacing = 0.4.sp
                )
            }
        }
    }
}

@Composable
fun ZpwBrandFooter(
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag("zpw_brand_footer"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        HorizontalDivider(
            thickness = 1.dp,
            color = colors.hairlineBorder.copy(alpha = 0.65f),
            modifier = Modifier.padding(bottom = 10.dp)
        )
        ZpwWordmark(fontSize = 13.sp, compact = true)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = stringResource(R.string.brand_creator_credit),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = colors.secondaryText,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.brand_powered_by),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = colors.emerald.copy(alpha = 0.9f),
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.brand_copyright_full),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
            color = colors.mutedText,
            textAlign = TextAlign.Center
        )
    }
}

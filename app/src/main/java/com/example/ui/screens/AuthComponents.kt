package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal object ZpwAuthPalette {
    val Background = Color(0xFF050706)
    val GlassSurface = Color(0xCC0D1210)
    val SecondarySurface = Color(0xFF131B17)
    val EmeraldPrimary = Color(0xFF13A66A)
    val EmeraldAccent = Color(0xFF25D98A)
    val PrimaryText = Color(0xFFFFFFFF)
    val SecondaryText = Color(0xFFA4AEA8)
    val GlassBorder = Color(0x403A5C4D)
    val SpecularTop = Color(0x33FFFFFF)
    val AppleSurface = Color(0xFF111614)
    val ErrorTint = Color(0xFFFF7E7E)
}

@Composable
internal fun ZpwAuthAmbientBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(color = ZpwAuthPalette.Background)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    ZpwAuthPalette.EmeraldPrimary.copy(alpha = 0.24f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.18f, size.height * 0.16f),
                radius = size.maxDimension * 0.55f
            ),
            radius = size.maxDimension * 0.55f,
            center = Offset(size.width * 0.18f, size.height * 0.16f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    ZpwAuthPalette.EmeraldAccent.copy(alpha = 0.11f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.88f, size.height * 0.82f),
                radius = size.maxDimension * 0.45f
            ),
            radius = size.maxDimension * 0.45f,
            center = Offset(size.width * 0.88f, size.height * 0.82f)
        )
    }
}

@Composable
internal fun ZpwAuthGlassCard(
    borderColor: Color = ZpwAuthPalette.GlassBorder,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = ZpwAuthPalette.GlassSurface,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.background(
                Brush.verticalGradient(
                    colors = listOf(
                        ZpwAuthPalette.SpecularTop.copy(alpha = 0.08f),
                        Color.Transparent,
                        Color(0x14050706)
                    )
                )
            )
        ) {
            content()
        }
    }
}

@Composable
internal fun ZpwAuthSegmentedSwitcher(
    isAdminSelected: Boolean,
    reducedMotion: Boolean,
    onSelectAdmin: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xAA080B09),
        border = BorderStroke(1.dp, ZpwAuthPalette.GlassBorder),
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val segmentWidth = maxWidth / 2
            val indicatorOffset by animateDpAsState(
                targetValue = if (isAdminSelected) segmentWidth else 0.dp,
                animationSpec = if (reducedMotion) spring(stiffness = 10_000f) else spring(stiffness = 460f, dampingRatio = 0.86f),
                label = "auth_segment_offset"
            )
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                ZpwAuthPalette.EmeraldPrimary,
                                Color(0xFF17BD78)
                            )
                        )
                    )
            )
            Row(modifier = Modifier.fillMaxSize()) {
                SegmentTabItem(
                    label = "Viewer",
                    selected = !isAdminSelected,
                    testTag = "auth_tab_signin",
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectAdmin(false) }
                )
                SegmentTabItem(
                    label = "Administrator",
                    selected = isAdminSelected,
                    testTag = "auth_tab_admin",
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectAdmin(true) }
                )
            }
        }
    }
}

@Composable
private fun SegmentTabItem(
    label: String,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val textColor by animateColorAsState(
        targetValue = if (selected) ZpwAuthPalette.PrimaryText else ZpwAuthPalette.SecondaryText,
        label = "auth_segment_text"
    )
    Box(
        modifier = modifier
            .fillMaxHeight()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
internal fun ZpwGoogleOAuthButton(
    label: String,
    isBusy: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = { if (!isBusy) onClick() },
        enabled = !isBusy,
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFFFFFFFF),
        border = BorderStroke(1.dp, Color(0xFFE2E8E4)),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .semantics { contentDescription = label }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = Color(0xFF1F2937),
                    strokeWidth = 2.dp
                )
            } else {
                GoogleGLogo(modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = Color(0xFF111827)
            )
        }
    }
}

@Composable
internal fun ZpwAppleOAuthButton(
    label: String,
    isBusy: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = { if (!isBusy) onClick() },
        enabled = !isBusy,
        shape = RoundedCornerShape(14.dp),
        color = ZpwAuthPalette.AppleSurface,
        border = BorderStroke(1.dp, ZpwAuthPalette.GlassBorder),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .semantics { contentDescription = label }
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = ZpwAuthPalette.PrimaryText,
                    strokeWidth = 2.dp
                )
            } else {
                AppleLogoMark(
                    tint = ZpwAuthPalette.PrimaryText,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = ZpwAuthPalette.PrimaryText
            )
        }
    }
}

@Composable
internal fun ZpwAuthFeatureHighlights(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        AuthFeatureRow(
            icon = Icons.Outlined.Movie,
            title = "Movies",
            subtitle = "Discover and stream authorised movies."
        )
        HorizontalDivider(color = ZpwAuthPalette.GlassBorder.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 8.dp))
        AuthFeatureRow(
            icon = Icons.Outlined.VideoLibrary,
            title = "Shorts",
            subtitle = "Watch, create and share short videos."
        )
        HorizontalDivider(color = ZpwAuthPalette.GlassBorder.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 8.dp))
        AuthFeatureRow(
            icon = Icons.Outlined.Groups,
            title = "Community",
            subtitle = "Follow creators and connect with others."
        )
    }
}

@Composable
private fun AuthFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(ZpwAuthPalette.EmeraldPrimary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ZpwAuthPalette.EmeraldAccent,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = ZpwAuthPalette.PrimaryText
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ZpwAuthPalette.SecondaryText
            )
        }
    }
}

@Composable
private fun GoogleGLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val strokeWidth = w * 0.20f
        val pad = strokeWidth * 0.55f
        val arcSize = Size(w - pad * 2f, w - pad * 2f)
        val topLeft = Offset(pad, pad)
        // Red top arc
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -140f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Yellow left arc
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 140f,
            sweepAngle = 82f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Green bottom arc
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 42f,
            sweepAngle = 102f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Blue right arc
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -10f,
            sweepAngle = 55f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Blue horizontal bar
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(w * 0.50f, w * 0.50f),
            end = Offset(w - pad * 0.6f, w * 0.50f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Butt
        )
    }
}

@Composable
private fun AppleLogoMark(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val leaf = Path().apply {
            moveTo(w * 0.53f, h * 0.23f)
            cubicTo(w * 0.54f, h * 0.12f, w * 0.63f, h * 0.05f, w * 0.72f, h * 0.05f)
            cubicTo(w * 0.72f, h * 0.15f, w * 0.64f, h * 0.24f, w * 0.53f, h * 0.23f)
            close()
        }
        drawPath(leaf, color = tint)

        val body = Path().apply {
            moveTo(w * 0.71f, h * 0.52f)
            cubicTo(w * 0.71f, h * 0.40f, w * 0.80f, h * 0.34f, w * 0.80f, h * 0.33f)
            cubicTo(w * 0.75f, h * 0.26f, w * 0.67f, h * 0.25f, w * 0.64f, h * 0.25f)
            cubicTo(w * 0.58f, h * 0.25f, w * 0.52f, h * 0.29f, w * 0.49f, h * 0.29f)
            cubicTo(w * 0.46f, h * 0.29f, w * 0.41f, h * 0.25f, w * 0.36f, h * 0.25f)
            cubicTo(w * 0.27f, h * 0.25f, w * 0.18f, h * 0.32f, w * 0.18f, h * 0.50f)
            cubicTo(w * 0.18f, h * 0.64f, w * 0.27f, h * 0.90f, w * 0.38f, h * 0.90f)
            cubicTo(w * 0.43f, h * 0.90f, w * 0.45f, h * 0.86f, w * 0.50f, h * 0.86f)
            cubicTo(w * 0.55f, h * 0.86f, w * 0.58f, h * 0.90f, w * 0.63f, h * 0.90f)
            cubicTo(w * 0.74f, h * 0.90f, w * 0.82f, h * 0.68f, w * 0.82f, h * 0.67f)
            cubicTo(w * 0.81f, h * 0.66f, w * 0.71f, h * 0.62f, w * 0.71f, h * 0.52f)
            close()
        }
        drawPath(body, color = tint)
    }
}

@Composable
internal fun ZpwLegalInfoDialog(
    title: String,
    body: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ZpwAuthPalette.SecondarySurface,
        title = { Text(title, color = ZpwAuthPalette.PrimaryText, fontWeight = FontWeight.Bold) },
        text = { Text(body, color = ZpwAuthPalette.SecondaryText, style = MaterialTheme.typography.bodySmall) },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = ZpwAuthPalette.EmeraldAccent)
            }
        }
    )
}

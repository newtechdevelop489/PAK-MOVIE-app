package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.navigation.ZpwDestination
import com.example.ui.theme.LocalZpwMotion
import com.example.ui.theme.ZpwTheme

/**
 * Floating horizontal black pill navigation track with a single physically sliding,
 * elevated Liquid Glass selection capsule matching the user's reference design.
 *
 * - Selected item renders inside the moving glossy capsule with icon + label.
 * - Unselected items display muted icons only (no labels until selected).
 * - Respects safe-area navigation insets and reduced motion settings.
 */
@Composable
fun LiquidGlassBottomNav(
    destinations: List<ZpwDestination>,
    currentDestination: ZpwDestination,
    onSelect: (ZpwDestination) -> Unit,
    modifier: Modifier = Modifier,
    onCreateClick: (() -> Unit)? = null
) {
    val colors = ZpwTheme.colors
    val motion = LocalZpwMotion.current
    val mappedSelection = ZpwDestination.bottomBarSelectionFor(currentDestination)
    val selectedIndex = destinations.indexOf(mappedSelection).coerceAtLeast(0)
    val hasCreateSlot = onCreateClick != null
    val createInsertIndex = destinations.size / 2
    val totalSlots = (destinations.size + if (hasCreateSlot) 1 else 0).coerceAtLeast(1)
    val visualSelectedSlot = if (hasCreateSlot && selectedIndex >= createInsertIndex) {
        selectedIndex + 1
    } else {
        selectedIndex
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .height(72.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            val trackWidth = maxWidth
            val slotWidth = trackWidth / totalSlots
            val capsuleWidth = (slotWidth + 10.dp).coerceAtMost(trackWidth * 0.25f)
            val rawTargetX = (slotWidth * visualSelectedSlot) + (slotWidth - capsuleWidth) / 2f
            val clampedTargetX = rawTargetX.coerceIn(0.dp, (trackWidth - capsuleWidth).coerceAtLeast(0.dp))

            val animatedCapsuleX by animateDpAsState(
                targetValue = clampedTargetX,
                animationSpec = motion.dpSpring(),
                label = "liquid_glass_capsule_x"
            )

            // Main floating black pill navigation track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .align(Alignment.Center)
                    .shadow(
                        elevation = 14.dp,
                        shape = RoundedCornerShape(30.dp),
                        ambientColor = Color.Black,
                        spotColor = Color.Black
                    )
                    .clip(RoundedCornerShape(30.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF0A0A0A),
                                Color(0xFF040404)
                            )
                        )
                    )
            )

            // Single movable Liquid Glass selection capsule
            Box(
                modifier = Modifier
                    .offset(x = animatedCapsuleX)
                    .width(capsuleWidth)
                    .height(68.dp)
                    .align(Alignment.CenterStart)
                    .shadow(
                        elevation = 16.dp,
                        shape = RoundedCornerShape(34.dp),
                        ambientColor = Color.White.copy(alpha = 0.14f),
                        spotColor = Color.Black
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val radius = CornerRadius(h / 2f, h / 2f)

                    // Translucent liquid glass body with dark depth and subtle emerald glow
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                colors.emerald.copy(alpha = 0.22f),
                                Color(0x26FFFFFF),
                                Color(0x160D0D0D),
                                Color(0x38050505)
                            ),
                            center = Offset(w * 0.5f, h * 0.25f),
                            radius = w * 0.85f
                        ),
                        cornerRadius = radius
                    )

                    // Subtle glossy upper light refraction arc
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.26f),
                                Color.White.copy(alpha = 0.04f),
                                Color.Transparent,
                                colors.emerald.copy(alpha = 0.14f)
                            )
                        ),
                        topLeft = Offset(1.5.dp.toPx(), 1.5.dp.toPx()),
                        size = Size(w - 3.dp.toPx(), h - 3.dp.toPx()),
                        cornerRadius = CornerRadius((h - 3.dp.toPx()) / 2f, (h - 3.dp.toPx()) / 2f)
                    )

                    // Reflective outer glass edge with bright top-left & emerald-tinted bottom-right rims
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.72f),
                                Color.White.copy(alpha = 0.18f),
                                colors.emeraldGlow.copy(alpha = 0.25f),
                                Color.White.copy(alpha = 0.50f)
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(w, h)
                        ),
                        cornerRadius = radius,
                        style = Stroke(width = 1.35.dp.toPx())
                    )
                }
            }

            // Navigation destinations + optional center TikTok-style + Create button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically
            ) {
                destinations.forEachIndexed { idx, dest ->
                    if (hasCreateSlot && idx == createInsertIndex) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("bottom_nav_create_plus")
                                .clickable(
                                    role = Role.Button,
                                    onClick = { onCreateClick?.invoke() }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.emerald,
                                border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.85f)),
                                shadowElevation = 6.dp,
                                modifier = Modifier
                                    .width(46.dp)
                                    .height(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Create post or upload",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                    val isSelected = dest == mappedSelection
                    val label = stringResource(dest.compactLabelRes)
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.08f else 1f,
                        animationSpec = motion.floatSpring(),
                        label = "nav_icon_scale_${dest.route}"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("bottom_nav_${dest.route}")
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Tab,
                                onClick = { onSelect(dest) }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = label,
                                tint = if (isSelected) colors.emeraldGlow else colors.mutedText,
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                            )

                            AnimatedVisibility(
                                visible = isSelected,
                                enter = if (motion.isMotionActive) {
                                    fadeIn() + scaleIn(initialScale = 0.85f)
                                } else {
                                    fadeIn(animationSpec = motion.fadeTween(0))
                                },
                                exit = if (motion.isMotionActive) {
                                    fadeOut() + scaleOut(targetScale = 0.85f)
                                } else {
                                    fadeOut(animationSpec = motion.fadeTween(0))
                                }
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = colors.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

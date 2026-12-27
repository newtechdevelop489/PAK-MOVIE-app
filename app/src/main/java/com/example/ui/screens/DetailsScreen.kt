package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.CastConnected
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.data.firebase.MovieReviewDoc
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.player.ZpwTvCastManager
import com.example.ui.player.ZpwTvCastSheet
import com.example.R
import com.example.ui.components.ZpwCinemaParticleField
import com.example.ui.components.ZpwEmeraldShockwaveOverlay
import com.example.ui.components.ZpwPosterGrid
import com.example.ui.components.zpwSpecularSweep
import com.example.ui.state.PlaceholderSlotSpec
import com.example.ui.state.StepOnePlaceholderCatalog
import com.example.ui.theme.LocalZpwMotion
import com.example.ui.theme.ZpwTheme
import com.example.ui.util.ZpwWindowClass
import com.example.ui.util.adaptivePosterColumns
import com.example.ui.util.horizontalContentPadding

@Composable
fun DetailsScreen(
    slot: PlaceholderSlotSpec,
    windowClass: ZpwWindowClass,
    isDownloadedOffline: Boolean = false,
    isDownloading: Boolean = false,
    isInMyList: Boolean = false,
    currentUserUid: String = "",
    isAdmin: Boolean = false,
    movieReviews: List<MovieReviewDoc> = emptyList(),
    onObserveReviews: (String) -> Unit = {},
    onSubmitReview: (movieId: String, rating: Int, comment: String) -> Unit = { _, _, _ -> },
    onDeleteReview: (reviewId: String) -> Unit = {},
    onBackClick: () -> Unit,
    onPlayPreview: (PlaceholderSlotSpec) -> Unit,
    onDownloadOffline: (PlaceholderSlotSpec) -> Unit = {},
    onRemoveOffline: (PlaceholderSlotSpec) -> Unit = {},
    onToggleMyList: (PlaceholderSlotSpec) -> Unit = {},
    onWatchlistUnavailable: () -> Unit = {},
    onPendingFeature: () -> Unit,
    onOpenDetails: (PlaceholderSlotSpec) -> Unit,
    onStatusNotice: (String) -> Unit = {},
    castManager: ZpwTvCastManager? = null,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    val motion = LocalZpwMotion.current
    val context = LocalContext.current
    val isCompact = windowClass == ZpwWindowClass.Compact
    val hPadding = horizontalContentPadding(windowClass)
    val relatedSlots = StepOnePlaceholderCatalog.relatedFor(slot)
    val localCastManager = remember(context, castManager) { castManager ?: ZpwTvCastManager(context) }
    val castState by localCastManager.state.collectAsStateWithLifecycle()
    var showCastSheet by remember { mutableStateOf(false) }

    val displayTags = remember(slot) {
        if (slot.tags.isNotEmpty()) {
            slot.tags
        } else {
            listOf(slot.pillar.displayName, slot.genre, slot.regionLabel, slot.formatLabel, slot.ageRating)
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
        }
    }

    LaunchedEffect(slot.id) {
        onObserveReviews(slot.id)
    }

    var playBurstKey by remember { mutableIntStateOf(0) }
    var selectedRating by rememberSaveable(slot.id) { mutableIntStateOf(5) }
    var reviewComment by rememberSaveable(slot.id) { mutableStateOf("") }
    val avgRating = remember(movieReviews) {
        if (movieReviews.isEmpty()) null else movieReviews.map { it.rating }.average()
    }

    val playInteraction = remember { MutableInteractionSource() }
    val playPressed by playInteraction.collectIsPressedAsState()
    val playScale by animateFloatAsState(
        targetValue = if (playPressed && motion.isMotionActive) 0.97f else 1f,
        animationSpec = motion.bouncySpring(),
        label = "details_play_scale"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isCompact) 300.dp else 360.dp)
        ) {
            Image(
                painter = painterResource(id = slot.landscapeArtworkRes),
                contentDescription = slot.slotTitle,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                colors.primaryBackground.copy(alpha = 0.45f),
                                Color.Transparent,
                                colors.primaryBackground.copy(alpha = 0.88f),
                                colors.primaryBackground
                            )
                        )
                    )
            )
            ZpwCinemaParticleField(
                intensity = 0.72f,
                modifier = Modifier.matchParentSize()
            )
            ZpwEmeraldShockwaveOverlay(
                triggerKey = playBurstKey,
                modifier = Modifier.matchParentSize()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.testTag("details_back_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = colors.primaryBackground.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, colors.hairlineBorder),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_navigate_back),
                                tint = colors.primaryText
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { showCastSheet = true },
                        modifier = Modifier.testTag("details_hero_cast_button")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (castState.isCasting) colors.emerald.copy(alpha = 0.85f) else colors.primaryBackground.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, if (castState.isCasting) colors.emeraldGlow else colors.hairlineBorder),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (castState.isCasting) Icons.Outlined.CastConnected else Icons.Outlined.Cast,
                                    contentDescription = "Cast to TV",
                                    tint = colors.primaryText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = { localCastManager.shareTitleToTv(context, slot.slotTitle, slot.hlsManifestUrl) },
                        modifier = Modifier.testTag("details_hero_share_button")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = colors.primaryBackground.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, colors.hairlineBorder),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Share,
                                    contentDescription = stringResource(R.string.action_share),
                                    tint = colors.primaryText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 1000.dp)
                .padding(horizontal = hPadding),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = slot.slotTitle,
                style = MaterialTheme.typography.displayMedium,
                color = colors.primaryText
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = slot.releaseYear,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondaryText
                )
                Surface(
                    shape = RoundedCornerShape(3.dp),
                    color = colors.elevatedSurface
                ) {
                    Text(
                        text = slot.ageRating,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primaryText
                    )
                }
                Text(
                    text = slot.durationLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondaryText
                )
                Surface(
                    shape = RoundedCornerShape(3.dp),
                    color = colors.elevatedSurface
                ) {
                    Text(
                        text = slot.formatLabel,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondaryText
                    )
                }
            }

            // Primary Play button -> plays offline downloaded copy if saved, or Authorised HLS stream
            Button(
                onClick = {
                    playBurstKey += 1
                    onPlayPreview(slot)
                },
                interactionSource = playInteraction,
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = playScale
                        scaleY = playScale
                    }
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .zpwSpecularSweep(durationMs = 2400, highlightAlpha = 0.28f)
                    .testTag("details_play_button"),
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primaryText,
                    contentColor = colors.primaryBackground
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isDownloadedOffline) {
                        stringResource(R.string.action_downloaded_offline)
                    } else {
                        stringResource(R.string.action_play)
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }

            // Offline Download Button (strictly requires internet to initiate download)
            if (slot.downloadable) {
                if (isDownloadedOffline) {
                    OutlinedButton(
                        onClick = { onRemoveOffline(slot) },
                        border = BorderStroke(1.dp, colors.emerald.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.emerald.copy(alpha = 0.14f),
                            contentColor = colors.primaryText
                        ),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("details_remove_download_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudDone,
                            contentDescription = null,
                            tint = colors.emeraldGlow,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_remove_download),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    Button(
                        onClick = { onDownloadOffline(slot) },
                        enabled = !isDownloading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("details_download_offline_button"),
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.elevatedSurface,
                            contentColor = colors.primaryText
                        )
                    ) {
                        if (isDownloading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = colors.emeraldGlow,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = null,
                                tint = colors.emeraldGlow,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                if (isDownloading) R.string.action_downloading else R.string.action_download_offline
                            ),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            Button(
                onClick = { onToggleMyList(slot) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("details_save_list_button"),
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isInMyList) colors.emerald.copy(alpha = 0.2f) else colors.secondarySurface,
                    contentColor = colors.primaryText
                )
            ) {
                Icon(
                    imageVector = if (isInMyList) Icons.Outlined.Check else Icons.Outlined.Add,
                    contentDescription = null,
                    tint = if (isInMyList) colors.emeraldGlow else colors.primaryText,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(if (isInMyList) R.string.action_added_list else R.string.action_save_list),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            // Tags chip row
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("details_tags_row")
            ) {
                items(displayTags) { tag ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.emerald.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.36f))
                    ) {
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = colors.emeraldGlow,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Synopsis section
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Synopsis",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText
                )
                Text(
                    text = slot.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.primaryText.copy(alpha = 0.92f)
                )
                val creatorLine = buildString {
                    if (slot.directorOrCreator.isNotBlank()) {
                        append("Directed / Created by ${slot.directorOrCreator}  •  ")
                    }
                    append("${slot.pillar.displayName}  •  ${slot.genre}  •  ${slot.regionLabel}")
                }
                Text(
                    text = creatorLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText
                )
            }

            // Cast & Creators horizontal list
            if (slot.castList.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.testTag("details_cast_section")
                ) {
                    Text(
                        text = "Cast & Featured",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(slot.castList) { actor ->
                            val initials = actor.split(" ")
                                .filter { it.isNotBlank() }
                                .take(2)
                                .joinToString("") { it.first().uppercase() }
                                .ifBlank { "Z" }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.secondarySurface,
                                border = BorderStroke(1.dp, colors.hairlineBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = colors.emerald.copy(alpha = 0.22f),
                                        border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.55f)),
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = initials,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = colors.emeraldGlow
                                            )
                                        }
                                    }
                                    Text(
                                        text = actor,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = colors.primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Availability, Trailer Preview, Audio & Subtitle Metadata Strip
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.secondarySurface,
                border = BorderStroke(1.dp, colors.hairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudDone,
                                contentDescription = null,
                                tint = colors.emeraldGlow,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = when {
                                    isDownloadedOffline -> "Available Offline (Saved on Device)"
                                    slot.hlsManifestUrl.startsWith("https://") -> "Adaptive HLS Stream Ready"
                                    else -> "Verified Fallback Stream Ready"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.emeraldGlow
                            )
                        }
                        if (avgRating != null) {
                            Text(
                                text = String.format(java.util.Locale.US, "★ %.1f (%d)", avgRating, movieReviews.size),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.gold
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Subtitles,
                            contentDescription = null,
                            tint = colors.secondaryText,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Quality: Auto / 360p–4K (source & network aware) · Subtitles & audio tracks load from HLS manifest",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                    }

                    OutlinedButton(
                        onClick = { onPlayPreview(slot) },
                        border = BorderStroke(1.dp, colors.emerald.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("details_trailer_preview_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PlayCircle,
                            contentDescription = null,
                            tint = colors.emeraldGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Watch Preview / Stream Now",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.primaryText
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                DetailsActionIcon(
                    icon = if (isInMyList) Icons.Outlined.Check else Icons.Outlined.Add,
                    label = stringResource(if (isInMyList) R.string.action_added_list else R.string.action_my_list),
                    onClick = { onToggleMyList(slot) },
                    testTag = "details_action_mylist"
                )
                DetailsActionIcon(
                    icon = if (castState.isCasting) Icons.Outlined.CastConnected else Icons.Outlined.Cast,
                    label = if (castState.isCasting) "Casting" else "Cast TV",
                    onClick = { showCastSheet = true },
                    testTag = "details_action_cast"
                )
                DetailsActionIcon(
                    icon = Icons.Outlined.ThumbUp,
                    label = stringResource(R.string.action_rate),
                    onClick = { onSubmitReview(slot.id, selectedRating, reviewComment.ifBlank { "Enjoyed this movie." }) },
                    testTag = "details_action_rate"
                )
                DetailsActionIcon(
                    icon = Icons.Outlined.Share,
                    label = stringResource(R.string.action_share),
                    onClick = { localCastManager.shareTitleToTv(context, slot.slotTitle, slot.hlsManifestUrl) },
                    testTag = "details_action_share"
                )
            }

            HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)

            // Movie Ratings & Reviews (Firestore Synced)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Ratings & Reviews (${movieReviews.size})",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Your Rating:",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.secondaryText,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                            (1..5).forEach { star ->
                                IconButton(
                                    onClick = { selectedRating = star },
                                    modifier = Modifier.testTag("details_star_$star")
                                ) {
                                    Icon(
                                        imageVector = if (star <= selectedRating) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                                        contentDescription = "Rate $star stars",
                                        tint = if (star <= selectedRating) colors.gold else colors.mutedText
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = reviewComment,
                            onValueChange = { reviewComment = it },
                            label = { Text("Write a movie review (optional)", color = colors.secondaryText) },
                            minLines = 2,
                            maxLines = 4,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = colors.elevatedSurface,
                                unfocusedContainerColor = colors.primaryBackground,
                                focusedBorderColor = colors.emeraldGlow,
                                unfocusedBorderColor = colors.hairlineBorder,
                                focusedTextColor = colors.primaryText,
                                unfocusedTextColor = colors.primaryText
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("details_review_input")
                        )

                        Button(
                            onClick = {
                                onSubmitReview(slot.id, selectedRating, reviewComment.trim())
                                reviewComment = ""
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.emerald,
                                contentColor = colors.primaryText
                            ),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("details_submit_review_button")
                        ) {
                            Text(
                                text = "Post Review ($selectedRating/5)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }

                if (movieReviews.isEmpty()) {
                    Text(
                        text = "No reviews yet. Be the first to rate this movie.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                } else {
                    movieReviews.forEach { review ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.secondarySurface,
                            border = BorderStroke(1.dp, colors.hairlineBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = review.authorName.ifBlank { "Viewer" },
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = colors.primaryText
                                        )
                                        Text(
                                            text = "★".repeat(review.rating.coerceIn(1, 5)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.gold
                                        )
                                    }
                                    if (review.comment.isNotBlank()) {
                                        Text(
                                            text = review.comment,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.secondaryText
                                        )
                                    }
                                }
                                if (isAdmin || (currentUserUid.isNotBlank() && review.userId == currentUserUid)) {
                                    IconButton(onClick = { onDeleteReview(review.id) }) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete review",
                                            tint = Color(0xFFFF8888)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = colors.hairlineBorder)

            Text(
                text = "Similar Movies",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.primaryText
            )

            ZpwPosterGrid(
                slots = relatedSlots,
                columns = adaptivePosterColumns(windowClass),
                showSubtitle = true,
                onSlotClick = onOpenDetails
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showCastSheet) {
        ZpwTvCastSheet(
            title = slot.slotTitle,
            streamUrl = slot.hlsManifestUrl,
            castManager = localCastManager,
            onFeedback = { msg -> onStatusNotice(msg) },
            onDismiss = { showCastSheet = false }
        )
    }
}

@Composable
private fun DetailsActionIcon(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = ZpwTheme.colors
    Column(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = colors.primaryText,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.secondaryText
        )
    }
}

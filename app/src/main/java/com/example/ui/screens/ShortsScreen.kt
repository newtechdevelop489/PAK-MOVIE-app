package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.firebase.FirestoreShortCommentDoc
import com.example.data.firebase.FirestoreShortDoc
import com.example.ui.components.ZpwCinemaParticleField
import com.example.ui.components.ZpwEmeraldShockwaveOverlay
import com.example.ui.components.ZpwPageHeader
import com.example.ui.components.ZpwPosterGrid
import com.example.ui.components.zpwSpecularSweep
import com.example.ui.state.PlaceholderSlotSpec
import com.example.ui.state.StepOnePlaceholderCatalog
import com.example.ui.state.ZpwMainViewModel.Companion.toSlotSpec
import com.example.ui.theme.LocalZpwMotion
import com.example.ui.theme.ZpwTheme
import com.example.ui.util.ZpwWindowClass
import com.example.ui.util.adaptivePosterColumns
import com.example.ui.util.horizontalContentPadding

@Composable
fun ShortsScreen(
    windowClass: ZpwWindowClass,
    selectedSlotIndex: Int,
    currentUserUid: String = "",
    isAdmin: Boolean = false,
    communityShorts: List<FirestoreShortDoc> = emptyList(),
    activeCommentShortId: String? = null,
    activeShortComments: List<FirestoreShortCommentDoc> = emptyList(),
    followingUids: Set<String> = emptySet(),
    savedShortIds: Set<String> = emptySet(),
    blockedUids: Set<String> = emptySet(),
    onSelectSlotIndex: (Int) -> Unit,
    onPlayPreview: (PlaceholderSlotSpec) -> Unit,
    onPreviewSlot: (PlaceholderSlotSpec) -> Unit,
    onPublishShort: (title: String, caption: String, genre: String, durationLabel: String, mediaUri: String) -> Unit = { _, _, _, _, _ -> },
    onLikeShort: (shortId: String) -> Unit = {},
    onToggleSaveShort: (FirestoreShortDoc, Boolean) -> Unit = { _, _ -> },
    onFollowCreator: (targetUid: String, targetName: String, isCurrentlyFollowing: Boolean) -> Unit = { _, _, _ -> },
    onReportShort: (shortId: String, reason: String) -> Unit = { _, _ -> },
    onBlockCreator: (creatorUid: String, creatorName: String) -> Unit = { _, _ -> },
    onOpenComments: (shortId: String) -> Unit = {},
    onCloseComments: () -> Unit = {},
    onPostComment: (shortId: String, text: String) -> Unit = { _, _ -> },
    onPostReply: (shortId: String, commentId: String, text: String) -> Unit = { _, _, _ -> },
    onDeleteShort: (shortId: String) -> Unit = {},
    onOpenCommunity: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    val motion = LocalZpwMotion.current
    val hPadding = horizontalContentPadding(windowClass)
    val isCompact = windowClass == ZpwWindowClass.Compact

    var activeFeedTab by rememberSaveable { mutableStateOf("Discover") }
    var replyTargetCommentId by rememberSaveable { mutableStateOf<String?>(null) }
    var replyDraft by rememberSaveable { mutableStateOf("") }

    val visibleCommunityShorts = remember(communityShorts, activeFeedTab, followingUids, blockedUids, currentUserUid) {
        val unblocked = communityShorts.filter { it.authorUid !in blockedUids }
        when (activeFeedTab) {
            "Following" -> unblocked.filter { it.authorUid in followingUids }
            "Creator Studio" -> unblocked.filter { it.authorUid == currentUserUid }
            else -> unblocked
        }
    }
    val combinedSlots = remember(visibleCommunityShorts, activeFeedTab) {
        if (activeFeedTab == "Discover") {
            visibleCommunityShorts.map { it.toSlotSpec() } + StepOnePlaceholderCatalog.shortSlots
        } else {
            visibleCommunityShorts.map { it.toSlotSpec() }
        }
    }
    val safeSlots = combinedSlots.ifEmpty { StepOnePlaceholderCatalog.shortSlots }
    val activeSlot = safeSlots[selectedSlotIndex.coerceIn(0, safeSlots.lastIndex)]
    val activeCommunityDoc = visibleCommunityShorts.firstOrNull { it.id == activeSlot.id }

    var playBurstKey by remember { mutableIntStateOf(0) }
    var showCreateShortDialog by rememberSaveable { mutableStateOf(false) }
    var shortTitle by rememberSaveable { mutableStateOf("") }
    var shortCaption by rememberSaveable { mutableStateOf("") }
    var shortGenre by rememberSaveable { mutableStateOf("Community") }
    var shortDuration by rememberSaveable { mutableStateOf("1m") }
    var shortMediaUri by rememberSaveable { mutableStateOf("") }

    var commentDraft by rememberSaveable { mutableStateOf("") }

    val shortVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            shortMediaUri = uri.toString()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = hPadding, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 1000.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ZpwPageHeader(title = stringResource(R.string.shorts_title))
                Button(
                    onClick = { showCreateShortDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("shorts_post_open_button")
                ) {
                    Icon(Icons.Outlined.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.shorts_post_cta), style = MaterialTheme.typography.labelLarge)
                }
            }

            // DISCOVER / FOLLOWING / CREATOR STUDIO Tabs (User Shorts separate from Admin Movie Studio)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("Discover", "Following", "Creator Studio").forEach { tab ->
                    val selected = activeFeedTab == tab
                    Surface(
                        onClick = { activeFeedTab = tab },
                        shape = RoundedCornerShape(20.dp),
                        color = if (selected) colors.emerald.copy(alpha = 0.25f) else colors.secondarySurface,
                        border = BorderStroke(1.dp, if (selected) colors.emeraldGlow else colors.hairlineBorder),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("shorts_tab_${tab.lowercase().replace(" ", "_")}")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Text(
                                text = tab,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
                                color = if (selected) colors.emeraldGlow else colors.secondaryText
                            )
                        }
                    }
                }
            }

            if (activeFeedTab == "Creator Studio") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val myShorts = communityShorts.filter { it.authorUid == currentUserUid }
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Shorts Creator Studio", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                        Text(
                            "${myShorts.size} Published · ${myShorts.sumOf { it.likesCount }} Total Likes · ${myShorts.sumOf { it.commentsCount }} Comments",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.emeraldGlow
                        )
                        Text(
                            "Open to all signed-in users. Movies remain Admin-only in Movie Studio. Schedule verified LIVE premieres via Events (external HTTPS HLS stream URL required on free tier — no fake live broadcasts).",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.secondaryText
                        )
                    }
                }
            } else if (activeFeedTab == "Following" && visibleCommunityShorts.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Your Following feed is quiet.", style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
                        OutlinedButton(onClick = onOpenCommunity, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Find Creators in Community")
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .fillMaxWidth()
                    .aspectRatio(9f / 15f)
                    .clip(RoundedCornerShape(10.dp))
                    .border(BorderStroke(1.25.dp, colors.emeraldGlow.copy(alpha = 0.45f)), RoundedCornerShape(10.dp))
                    .background(colors.secondarySurface)
            ) {
                AnimatedContent(
                    targetState = activeSlot,
                    transitionSpec = {
                        if (motion.isMotionActive) {
                            (fadeIn(motion.fadeTween(240)) +
                                slideInVertically(motion.intOffsetTransition()) { it / 12 } +
                                scaleIn(initialScale = 0.96f, animationSpec = motion.floatSpring()))
                                .togetherWith(
                                    fadeOut(motion.fadeTween(160)) +
                                        slideOutVertically(motion.intOffsetTransition()) { -it / 16 } +
                                        scaleOut(targetScale = 0.97f, animationSpec = motion.floatSpring())
                                )
                        } else {
                            EnterTransition.None.togetherWith(ExitTransition.None)
                        }
                    },
                    label = "shorts_stage_transition"
                ) { targetSlot ->
                    val matchingCommunity = communityShorts.firstOrNull { it.id == targetSlot.id }
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = targetSlot.artworkRes),
                            contentDescription = targetSlot.slotTitle,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            colors.primaryBackground.copy(alpha = 0.90f)
                                        )
                                    )
                                )
                        )

                        ZpwCinemaParticleField(
                            intensity = 0.65f,
                            modifier = Modifier.fillMaxSize()
                        )

                        ZpwEmeraldShockwaveOverlay(
                            triggerKey = playBurstKey,
                            modifier = Modifier.fillMaxSize()
                        )

                        if (matchingCommunity != null && (isAdmin || matchingCommunity.authorUid == currentUserUid)) {
                            IconButton(
                                onClick = { onDeleteShort(matchingCommunity.id) },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete short",
                                    tint = Color(0xFFFF8888)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = targetSlot.slotTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.primaryText
                            )
                            Text(
                                text = if (matchingCommunity != null) {
                                    "By ${matchingCommunity.authorName} · ${matchingCommunity.genre} · ${matchingCommunity.durationLabel}"
                                } else {
                                    "${targetSlot.durationLabel} · ${targetSlot.genre}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                            if (matchingCommunity != null && matchingCommunity.caption.isNotBlank()) {
                                Text(
                                    text = matchingCommunity.caption,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.primaryText.copy(alpha = 0.85f),
                                    maxLines = 2
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        playBurstKey += 1
                                        onPlayPreview(targetSlot)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .zpwSpecularSweep(durationMs = 2400, highlightAlpha = 0.28f)
                                        .testTag("shorts_play_button"),
                                    shape = RoundedCornerShape(4.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.primaryText,
                                        contentColor = colors.primaryBackground
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.action_play),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                                Button(
                                    onClick = { onPreviewSlot(targetSlot) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("shorts_info_button"),
                                    shape = RoundedCornerShape(4.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.elevatedSurface,
                                        contentColor = colors.primaryText
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.action_more_info),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Community Like, Comments, Save, Follow, Report & Block Bar for Community Shorts
            if (activeCommunityDoc != null) {
                val isSaved = activeCommunityDoc.id in savedShortIds
                val isFollowingAuthor = activeCommunityDoc.authorUid in followingUids
                Column(
                    modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onLikeShort(activeCommunityDoc.id) },
                            border = BorderStroke(1.dp, colors.hairlineBorder),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("shorts_like_button")
                        ) {
                            Icon(Icons.Outlined.FavoriteBorder, contentDescription = null, tint = colors.emeraldGlow, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("${activeCommunityDoc.likesCount}", color = colors.primaryText)
                        }
                        Button(
                            onClick = { onOpenComments(activeCommunityDoc.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = colors.elevatedSurface),
                            modifier = Modifier
                                .weight(1.4f)
                                .heightIn(min = 48.dp)
                                .testTag("shorts_comments_button")
                        ) {
                            Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = colors.emeraldGlow, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${stringResource(R.string.shorts_comments_cta)} (${activeCommunityDoc.commentsCount})",
                                color = colors.primaryText
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onToggleSaveShort(activeCommunityDoc, isSaved) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(if (isSaved) "Saved" else "Save", color = colors.primaryText, maxLines = 1)
                        }
                        if (activeCommunityDoc.authorUid != currentUserUid && activeCommunityDoc.authorUid.isNotBlank()) {
                            OutlinedButton(
                                onClick = { onFollowCreator(activeCommunityDoc.authorUid, activeCommunityDoc.authorName, isFollowingAuthor) },
                                modifier = Modifier.weight(1.1f).heightIn(min = 48.dp)
                            ) {
                                Text(if (isFollowingAuthor) "Following" else "Follow", color = colors.emeraldGlow, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onReportShort(activeCommunityDoc.id, "Inappropriate content") },
                                modifier = Modifier.weight(0.9f).heightIn(min = 48.dp)
                            ) {
                                Text("Report", color = Color(0xFFFF8888), maxLines = 1)
                            }
                        }
                    }
                }
            }

            ZpwPosterGrid(
                slots = combinedSlots,
                columns = adaptivePosterColumns(windowClass),
                aspectRatio = 9f / 15f,
                showSubtitle = true,
                onSlotClick = { clicked ->
                    val idx = combinedSlots.indexOfFirst { it.id == clicked.id }
                    if (idx >= 0) onSelectSlotIndex(idx)
                }
            )

            Spacer(modifier = Modifier.height(if (isCompact) 96.dp else 16.dp))
        }
    }

    // Open Community Short Composer Dialog (Any Signed-In User)
    if (showCreateShortDialog) {
        val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.emerald,
            unfocusedBorderColor = colors.hairlineBorder,
            focusedTextColor = colors.primaryText,
            unfocusedTextColor = colors.primaryText
        )
        AlertDialog(
            onDismissRequest = { showCreateShortDialog = false },
            containerColor = colors.secondarySurface,
            title = {
                Text(
                    text = stringResource(R.string.shorts_post_cta),
                    color = colors.primaryText,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = shortTitle,
                        onValueChange = { shortTitle = it },
                        label = { Text("Short Title", color = colors.secondaryText) },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("short_compose_title")
                    )
                    OutlinedTextField(
                        value = shortCaption,
                        onValueChange = { shortCaption = it },
                        label = { Text("Caption / Story", color = colors.secondaryText) },
                        minLines = 2,
                        maxLines = 3,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("short_compose_caption")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = shortGenre,
                            onValueChange = { shortGenre = it },
                            label = { Text("Tag", color = colors.secondaryText) },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = shortDuration,
                            onValueChange = { shortDuration = it },
                            label = { Text("Length", color = colors.secondaryText) },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(0.7f)
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            shortVideoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        border = BorderStroke(1.dp, colors.emerald.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.VideoFile, contentDescription = null, tint = colors.emeraldGlow)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (shortMediaUri.isBlank()) "Attach Video Clip (Optional)" else "Clip Attached",
                            color = colors.primaryText
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onPublishShort(shortTitle, shortCaption, shortGenre, shortDuration, shortMediaUri)
                        shortTitle = ""
                        shortCaption = ""
                        shortMediaUri = ""
                        showCreateShortDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("short_compose_submit")
                ) {
                    Text(stringResource(R.string.shorts_post_submit))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCreateShortDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.action_close), color = colors.secondaryText)
                }
            }
        )
    }

    // Open Community Comments Dialog for active Short
    if (activeCommentShortId != null) {
        val commentFieldColors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.emerald,
            unfocusedBorderColor = colors.hairlineBorder,
            focusedTextColor = colors.primaryText,
            unfocusedTextColor = colors.primaryText
        )
        AlertDialog(
            onDismissRequest = onCloseComments,
            containerColor = colors.secondarySurface,
            title = {
                Text(
                    text = stringResource(R.string.shorts_comments_cta),
                    color = colors.primaryText,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (activeShortComments.isEmpty()) {
                        Text(
                            text = "No comments yet. Be the first to comment!",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            activeShortComments.forEach { comment ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = colors.elevatedSurface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = comment.authorName,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = colors.emeraldGlow
                                        )
                                        Text(
                                            text = comment.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.primaryText
                                        )
                                        TextButton(
                                            onClick = { replyTargetCommentId = comment.id },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Reply", style = MaterialTheme.typography.labelSmall, color = colors.emeraldGlow)
                                        }
                                        if (replyTargetCommentId == comment.id) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                OutlinedTextField(
                                                    value = replyDraft,
                                                    onValueChange = { replyDraft = it },
                                                    placeholder = { Text("Write a reply…") },
                                                    singleLine = true,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                IconButton(onClick = {
                                                    if (replyDraft.isNotBlank()) {
                                                        onPostReply(activeCommentShortId, comment.id, replyDraft)
                                                        replyDraft = ""
                                                        replyTargetCommentId = null
                                                    }
                                                }) {
                                                    Icon(Icons.Rounded.Send, contentDescription = "Send reply", tint = colors.emeraldGlow)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = colors.hairlineBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = commentDraft,
                            onValueChange = { commentDraft = it },
                            placeholder = {
                                Text(stringResource(R.string.shorts_comment_hint), color = colors.mutedText)
                            },
                            singleLine = true,
                            colors = commentFieldColors,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("shorts_comment_input")
                        )
                        IconButton(
                            onClick = {
                                if (commentDraft.isNotBlank()) {
                                    onPostComment(activeCommentShortId, commentDraft)
                                    commentDraft = ""
                                }
                            },
                            modifier = Modifier.testTag("shorts_comment_send")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Send,
                                contentDescription = "Send comment",
                                tint = colors.emeraldGlow
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = onCloseComments,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.action_close), color = colors.emeraldGlow)
                }
            }
        )
    }
}

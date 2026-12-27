package com.example.ui.screens.admin

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.firebase.SocialAiPostDoc
import com.example.data.firebase.SocialPageDoc
import com.example.data.firebase.SocialPlatform
import com.example.data.firebase.SocialPostStatus
import com.example.data.firebase.SocialPublishTarget
import com.example.data.firebase.SocialUrlValidator
import com.example.ui.theme.ZpwTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminSocialPagesSection(
    data: AdminDashboardData,
    callbacks: AdminDashboardCallbacks
) {
    val colors = ZpwTheme.colors
    val context = LocalContext.current

    var editingId by rememberSaveable { mutableStateOf("") }
    var label by rememberSaveable { mutableStateOf("") }
    var handle by rememberSaveable { mutableStateOf("") }
    var pageUrl by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var autoPublishEnabled by rememberSaveable { mutableStateOf(true) }
    var requireApproval by rememberSaveable { mutableStateOf(true) }
    var cadenceHours by rememberSaveable { mutableIntStateOf(24) }
    var publishTargetId by rememberSaveable { mutableStateOf(SocialPublishTarget.BOTH.id) }
    var formError by rememberSaveable { mutableStateOf<String?>(null) }
    var postFilter by rememberSaveable { mutableStateOf("all") }

    val detectedPlatform = SocialPlatform.detectFromUrl(pageUrl)

    fun clearForm() {
        editingId = ""
        label = ""
        handle = ""
        pageUrl = ""
        description = ""
        autoPublishEnabled = true
        requireApproval = true
        cadenceHours = 24
        publishTargetId = SocialPublishTarget.BOTH.id
        formError = null
    }

    fun openExternalUrl(url: String) {
        val valid = SocialUrlValidator.normalizeAndValidateHttpsUrl(url) ?: return
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(valid))
            context.startActivity(intent)
        }
    }

    val draftCount = data.socialAiPosts.count { it.statusEnum == SocialPostStatus.DRAFT }
    val publishedCount = data.socialAiPosts.count { it.statusEnum == SocialPostStatus.PUBLISHED }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Summary + honest scope notice
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = colors.emeraldGlow,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Official Social Pages & AI In-App Auto-Publishing",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText
                    )
                }
                Text(
                    text = "${data.socialPages.size} Linked Pages · $draftCount Pending Approval · $publishedCount Published Live",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.emeraldGlow
                )
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = colors.mutedText,
                        modifier = Modifier.size(15.dp).padding(top = 2.dp)
                    )
                    Text(
                        text = "Gemini automatically drafts and publishes branded posts inside ZindaPakWatch Community & Announcements using your linked official pages and catalog. Reading private feeds or auto-posting outward to Instagram, TikTok, Facebook, X, or YouTube requires those platforms' official OAuth APIs and is not active here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
            }
        }

        // Add / Edit Official Page Card
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.hairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (editingId.isBlank()) "Add Official Social Media Page" else "Edit Official Social Media Page",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.primaryText
                )
                OutlinedTextField(
                    value = pageUrl,
                    onValueChange = {
                        pageUrl = it
                        formError = null
                    },
                    label = { Text("Social Page Link (https://...)") },
                    placeholder = { Text("https://www.youtube.com/@yourchannel") },
                    leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                    supportingText = {
                        if (pageUrl.isNotBlank()) {
                            Text("Detected platform: ${detectedPlatform.displayName}")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("social_page_url_input")
                )
                Text(
                    text = "All Supported Platforms (${SocialPlatform.entries.size}) — swipe & tap to prefill:",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        SocialPlatform.TELEGRAM to "https://t.me/",
                        SocialPlatform.YOUTUBE to "https://www.youtube.com/@",
                        SocialPlatform.INSTAGRAM to "https://www.instagram.com/",
                        SocialPlatform.TIKTOK to "https://www.tiktok.com/@",
                        SocialPlatform.FACEBOOK to "https://www.facebook.com/",
                        SocialPlatform.WHATSAPP to "https://whatsapp.com/channel/",
                        SocialPlatform.X_TWITTER to "https://x.com/",
                        SocialPlatform.THREADS to "https://www.threads.net/@",
                        SocialPlatform.SNAPCHAT to "https://www.snapchat.com/add/",
                        SocialPlatform.DISCORD to "https://discord.gg/",
                        SocialPlatform.BLUESKY to "https://bsky.app/profile/",
                        SocialPlatform.REDDIT to "https://www.reddit.com/r/",
                        SocialPlatform.LINKEDIN to "https://www.linkedin.com/company/",
                        SocialPlatform.TWITCH to "https://www.twitch.tv/",
                        SocialPlatform.KICK to "https://kick.com/",
                        SocialPlatform.LETTERBOXD to "https://letterboxd.com/",
                        SocialPlatform.IMDB to "https://www.imdb.com/",
                        SocialPlatform.PINTEREST to "https://www.pinterest.com/",
                        SocialPlatform.SNACKVIDEO to "https://www.snackvideo.com/",
                        SocialPlatform.LIKEE to "https://likee.video/@",
                        SocialPlatform.RUMBLE to "https://rumble.com/",
                        SocialPlatform.DAILYMOTION to "https://www.dailymotion.com/",
                        SocialPlatform.VIMEO to "https://vimeo.com/",
                        SocialPlatform.SPOTIFY to "https://open.spotify.com/",
                        SocialPlatform.SOUNDCLOUD to "https://soundcloud.com/",
                        SocialPlatform.SUBSTACK to "https://substack.com/@",
                        SocialPlatform.MEDIUM to "https://medium.com/@",
                        SocialPlatform.PATREON to "https://www.patreon.com/",
                        SocialPlatform.MASTODON to "https://mastodon.social/@",
                        SocialPlatform.TUMBLR to "https://www.tumblr.com/",
                        SocialPlatform.SIGNAL to "https://signal.group/",
                        SocialPlatform.BEREAL to "https://bere.al/",
                        SocialPlatform.LEMON8 to "https://www.lemon8-app.com/",
                        SocialPlatform.QUORA to "https://www.quora.com/",
                        SocialPlatform.CLUBHOUSE to "https://www.clubhouse.com/",
                        SocialPlatform.VK to "https://vk.com/",
                        SocialPlatform.WECHAT to "https://www.wechat.com/",
                        SocialPlatform.LINE to "https://line.me/",
                        SocialPlatform.WEBSITE_RSS to "https://zindapakwatch.com/"
                    ).forEach { (platform, prefix) ->
                        FilterChip(
                            selected = pageUrl.isNotBlank() && detectedPlatform == platform,
                            onClick = {
                                if (pageUrl.isBlank() || detectedPlatform != platform) {
                                    pageUrl = prefix
                                }
                                if (label.isBlank()) {
                                    label = "ZindaPakWatch ${platform.displayName}"
                                }
                                formError = null
                            },
                            label = { Text(platform.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.emerald.copy(alpha = 0.25f),
                                selectedLabelColor = colors.emeraldGlow
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("social_chip_${platform.id}")
                        )
                    }
                }
                OutlinedTextField(
                    value = label,
                    onValueChange = {
                        label = it
                        formError = null
                    },
                    label = { Text("Display Label") },
                    placeholder = { Text("ZindaPakWatch Official YouTube") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("social_page_label_input")
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it },
                    label = { Text("Handle (optional)") },
                    placeholder = { Text("@zindapakwatch") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Focus / Content Notes for AI (optional)") },
                    placeholder = { Text("Pakistani movie spotlights, premieres, and short film highlights") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Enable AI Auto-Publish inside ZindaPakWatch",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.primaryText
                        )
                        Text(
                            "Checks cooldown when Admin opens the app (max 1 post per session).",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                    }
                    Switch(
                        checked = autoPublishEnabled,
                        onCheckedChange = { autoPublishEnabled = it },
                        modifier = Modifier.testTag("social_page_autopublish_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Require Admin approval before publishing",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.primaryText
                        )
                        Text(
                            "When ON, AI saves posts as drafts for review.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                    }
                    Switch(
                        checked = requireApproval,
                        onCheckedChange = { requireApproval = it },
                        modifier = Modifier.testTag("social_page_approval_switch")
                    )
                }

                Text("Auto-Publish Cadence", style = MaterialTheme.typography.labelMedium, color = colors.secondaryText)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SocialUrlValidator.VALID_CADENCE_HOURS.forEach { hrs ->
                        FilterChip(
                            selected = cadenceHours == hrs,
                            onClick = { cadenceHours = hrs },
                            label = { Text("Every ${hrs}h") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.emerald.copy(alpha = 0.25f),
                                selectedLabelColor = colors.emeraldGlow
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                Text("Publish Destination", style = MaterialTheme.typography.labelMedium, color = colors.secondaryText)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SocialPublishTarget.entries.forEach { target ->
                        FilterChip(
                            selected = publishTargetId == target.id,
                            onClick = { publishTargetId = target.id },
                            label = { Text(target.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.emerald.copy(alpha = 0.25f),
                                selectedLabelColor = colors.emeraldGlow
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                formError?.let { err ->
                    Text(err, style = MaterialTheme.typography.labelSmall, color = Color(0xFFFF7A7A))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            val normalizedUrl = SocialUrlValidator.normalizeAndValidateHttpsUrl(pageUrl)
                            when {
                                normalizedUrl == null -> {
                                    formError = "Enter a valid https:// social page link (e.g., https://instagram.com/yourpage)."
                                }
                                label.trim().isEmpty() -> {
                                    formError = "Enter a display label for this social page."
                                }
                                else -> {
                                    callbacks.onSaveSocialPage(
                                        SocialPageDoc(
                                            id = editingId,
                                            label = label.trim(),
                                            handle = handle.trim(),
                                            platform = SocialPlatform.detectFromUrl(normalizedUrl).id,
                                            pageUrl = normalizedUrl,
                                            description = description.trim(),
                                            autoPublishEnabled = autoPublishEnabled,
                                            requireApprovalBeforePublish = requireApproval,
                                            cadenceHours = cadenceHours,
                                            publishTarget = publishTargetId
                                        )
                                    )
                                    clearForm()
                                }
                            }
                        },
                        enabled = !data.isSocialAiBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("save_social_page_button")
                    ) {
                        Text(if (editingId.isBlank()) "Save Social Page" else "Update Page")
                    }
                    if (editingId.isNotBlank() || pageUrl.isNotBlank() || label.isNotBlank()) {
                        OutlinedButton(
                            onClick = { clearForm() },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Clear")
                        }
                    }
                }
            }
        }

        // Saved Official Pages List
        Text(
            text = "Linked Official Pages (${data.socialPages.size})",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = colors.primaryText
        )

        if (data.socialPages.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.secondarySurface,
                border = BorderStroke(1.dp, colors.hairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "No official social pages added yet. Paste an https:// link above to let AI generate and publish branded updates inside ZindaPakWatch.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            data.socialPages.forEach { page ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(
                        1.dp,
                        if (page.autoPublishEnabled) colors.emeraldGlow.copy(alpha = 0.4f) else colors.hairlineBorder
                    ),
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = page.label,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.primaryText
                                )
                                Text(
                                    text = "${page.platformEnum.displayName}${if (page.handle.isNotBlank()) " · ${page.handle}" else ""} · Every ${page.cadenceHours}h · ${page.postsPublishedCount} published",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.emeraldGlow
                                )
                                Text(
                                    text = page.pageUrl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.mutedText,
                                    maxLines = 1
                                )
                            }
                            Switch(
                                checked = page.autoPublishEnabled,
                                onCheckedChange = { callbacks.onToggleSocialPageAutoPublish(page.id, it) }
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = { callbacks.onGenerateSocialAiPost(page) },
                                enabled = !data.isSocialAiBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("generate_social_post_${page.id}")
                            ) {
                                if (data.isSocialAiBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = colors.primaryText
                                    )
                                } else {
                                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (page.requireApprovalBeforePublish) "AI Draft Now" else "AI Publish Now")
                            }
                            OutlinedButton(
                                onClick = { openExternalUrl(page.pageUrl) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Open")
                            }
                            IconButton(
                                onClick = {
                                    editingId = page.id
                                    label = page.label
                                    handle = page.handle
                                    pageUrl = page.pageUrl
                                    description = page.description
                                    autoPublishEnabled = page.autoPublishEnabled
                                    requireApproval = page.requireApprovalBeforePublish
                                    cadenceHours = page.cadenceHours
                                    publishTargetId = page.publishTarget
                                    formError = null
                                }
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit social page", tint = colors.secondaryText)
                            }
                            IconButton(
                                onClick = { callbacks.onDeleteSocialPage(page.id) }
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete social page", tint = Color(0xFFFF8888))
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = colors.hairlineBorder)

        // AI Generated Posts Queue & History
        Text(
            text = "AI Posts Queue & History (${data.socialAiPosts.size})",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = colors.primaryText
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "all" to "All",
                SocialPostStatus.DRAFT.id to "Pending ($draftCount)",
                SocialPostStatus.PUBLISHED.id to "Published ($publishedCount)",
                SocialPostStatus.REJECTED.id to "Rejected"
            ).forEach { (id, textLabel) ->
                FilterChip(
                    selected = postFilter == id,
                    onClick = { postFilter = id },
                    label = { Text(textLabel) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.emerald.copy(alpha = 0.25f),
                        selectedLabelColor = colors.emeraldGlow
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        val filteredPosts = if (postFilter == "all") {
            data.socialAiPosts
        } else {
            data.socialAiPosts.filter { it.status == postFilter }
        }

        if (filteredPosts.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.secondarySurface,
                border = BorderStroke(1.dp, colors.hairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "No AI-generated social posts in this filter yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            filteredPosts.forEach { post ->
                AdminSocialAiPostCard(
                    post = post,
                    isBusy = data.isSocialAiBusy,
                    onApprove = { callbacks.onApproveSocialAiPost(post) },
                    onReject = { callbacks.onRejectSocialAiPost(post) },
                    onOpenLink = { openExternalUrl(post.sourcePageUrl) },
                    onDelete = { callbacks.onDeleteSocialAiPost(post.id) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminSocialAiPostCard(
    post: SocialAiPostDoc,
    isBusy: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onOpenLink: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = ZpwTheme.colors
    val statusColor = when (post.statusEnum) {
        SocialPostStatus.PUBLISHED -> colors.emeraldGlow
        SocialPostStatus.DRAFT -> colors.gold
        SocialPostStatus.REJECTED -> Color(0xFFFF8888)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.secondarySurface,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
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
                Text(
                    text = "${post.platformEnum.displayName} · ${post.pageLabel}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.emeraldGlow
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = post.statusEnum.displayName,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = post.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.primaryText
            )
            Text(
                text = post.caption,
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText
            )
            if (post.hashtags.isNotEmpty()) {
                Text(
                    text = post.hashtags.joinToString(" "),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.emeraldGlow
                )
            }
            if (post.relatedMovieTitle.isNotBlank()) {
                Text(
                    text = "Featured Movie: ${post.relatedMovieTitle}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.gold
                )
            }
            Text(
                text = "AI-Generated${if (post.modelUsed.isNotBlank()) " · ${post.modelUsed}" else ""} · Target: ${post.targetEnum.displayName}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedText
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (post.statusEnum == SocialPostStatus.DRAFT) {
                    Button(
                        onClick = onApprove,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Approve & Publish")
                    }
                    OutlinedButton(
                        onClick = onReject,
                        enabled = !isBusy,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Reject")
                    }
                }
                OutlinedButton(
                    onClick = onOpenLink,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(post.callToAction.ifBlank { "Open Page" })
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete AI post", tint = Color(0xFFFF8888))
                }
            }
        }
    }
}

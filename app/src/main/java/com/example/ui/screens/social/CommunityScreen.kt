package com.example.ui.screens.social

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.ui.platform.LocalContext
import com.example.data.firebase.FollowDoc
import com.example.data.firebase.FriendRequestDoc
import com.example.data.firebase.FriendshipDoc
import com.example.data.firebase.MessagingPrivacy
import com.example.data.firebase.PublicUserProfileSummary
import com.example.data.firebase.SocialAiPostDoc
import com.example.data.firebase.SocialPageDoc
import com.example.data.firebase.SocialPostStatus
import com.example.data.firebase.SocialUrlValidator
import com.example.data.firebase.UserBlockDoc
import com.example.ui.theme.ZpwTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommunityScreen(
    currentUserUid: String,
    currentUserName: String,
    myUsername: String,
    myBio: String,
    myIsPrivate: Boolean,
    myMessagingPrivacy: MessagingPrivacy,
    searchResults: List<PublicUserProfileSummary>,
    friendRequests: List<FriendRequestDoc>,
    friendships: List<FriendshipDoc>,
    follows: List<FollowDoc>,
    blockedUsers: List<UserBlockDoc>,
    officialPages: List<SocialPageDoc> = emptyList(),
    officialAiPosts: List<SocialAiPostDoc> = emptyList(),
    onBackClick: () -> Unit,
    onSearchUsers: (String) -> Unit,
    onSendFriendRequest: (toUid: String, toName: String) -> Unit,
    onRespondFriendRequest: (FriendRequestDoc, accept: Boolean) -> Unit,
    onCancelOrRemoveFriend: (id: String, isFriendship: Boolean) -> Unit,
    onFollowUser: (targetUid: String, targetName: String) -> Unit,
    onUnfollowUser: (targetUid: String) -> Unit,
    onApproveFollow: (followId: String) -> Unit,
    onOpenChat: (peerUid: String, peerName: String) -> Unit,
    onBlockUser: (targetUid: String, targetName: String) -> Unit,
    onUnblockUser: (targetUid: String) -> Unit,
    onReportUser: (targetUid: String, reason: String) -> Unit,
    onSaveProfile: (username: String, displayName: String, bio: String, isPrivate: Boolean, messagingPrivacy: MessagingPrivacy) -> Unit,
    onOpenMessages: () -> Unit,
    onOpenNotifications: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    BackHandler(onBack = onBackClick)

    var activeTab by rememberSaveable { mutableStateOf("Discover") }
    var peopleQuery by rememberSaveable { mutableStateOf("") }

    var editUsername by rememberSaveable(myUsername) { mutableStateOf(myUsername) }
    var editName by rememberSaveable(currentUserName) { mutableStateOf(currentUserName) }
    var editBio by rememberSaveable(myBio) { mutableStateOf(myBio) }
    var editPrivate by rememberSaveable(myIsPrivate) { mutableStateOf(myIsPrivate) }
    var editMsgPrivacy by rememberSaveable(myMessagingPrivacy.id) { mutableStateOf(myMessagingPrivacy.id) }

    val blockedIds = blockedUsers.map { it.blockedUid }.toSet()
    val incomingRequests = friendRequests.filter { it.toUid == currentUserUid && it.status == "pending" }
    val outgoingRequests = friendRequests.filter { it.fromUid == currentUserUid && it.status == "pending" }
    val myFollowing = follows.filter { it.followerUid == currentUserUid }
    val myFollowers = follows.filter { it.targetUid == currentUserUid }
    val pendingFollowApprovals = myFollowers.filter { it.status == "pending" }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.primaryBackground)
            .statusBarsPadding()
    ) {
        // Header
        Surface(color = colors.secondarySurface, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBackClick, modifier = Modifier.testTag("community_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.primaryText)
                    }
                    Column {
                        Text("Community", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                        Text("Friends · Followers · Profiles", style = MaterialTheme.typography.labelSmall, color = colors.emeraldGlow)
                    }
                }
                Row {
                    OutlinedButton(onClick = onOpenMessages, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Chats")
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    OutlinedButton(onClick = onOpenNotifications, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Alerts")
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 900.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Discover", "Friends", "Following", "My Profile").forEach { tab ->
                        val suffix = when (tab) {
                            "Friends" -> if (incomingRequests.isNotEmpty()) " (${incomingRequests.size})" else " (${friendships.size})"
                            "Following" -> " (${myFollowing.size}/${myFollowers.size})"
                            else -> ""
                        }
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            label = { Text("$tab$suffix") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.emerald.copy(alpha = 0.25f),
                                selectedLabelColor = colors.emeraldGlow
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                when (activeTab) {
                    "Discover" -> {
                        val publishedOfficialPosts = officialAiPosts.filter { it.statusEnum == SocialPostStatus.PUBLISHED }
                        if (officialPages.isNotEmpty() || publishedOfficialPosts.isNotEmpty()) {
                            OfficialPagesAndPostsSection(
                                officialPages = officialPages,
                                publishedPosts = publishedOfficialPosts
                            )
                        }
                        OutlinedTextField(
                            value = peopleQuery,
                            onValueChange = {
                                peopleQuery = it
                                onSearchUsers(it)
                            },
                            label = { Text("Search by @username") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("community_search_input")
                        )
                        val visible = searchResults.filter { it.userId != currentUserUid && it.userId !in blockedIds }
                        if (visible.isEmpty()) {
                            SocialInfoCard("Search registered ZindaPakWatch members by their unique @username to send Friend Requests or Follow creators. Friends and Following remain separate.")
                        } else {
                            visible.forEach { person ->
                                val isFollowing = myFollowing.any { it.targetUid == person.userId }
                                val isFriend = friendships.any { person.userId in it.participants }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = colors.secondarySurface,
                                    border = BorderStroke(1.dp, colors.hairlineBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Column {
                                                Text(person.displayName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                                                Text("@${person.username}", style = MaterialTheme.typography.labelSmall, color = colors.emeraldGlow)
                                            }
                                            Row {
                                                IconButton(onClick = { onBlockUser(person.userId, person.displayName) }) {
                                                    Icon(Icons.Outlined.Block, contentDescription = "Block user", tint = colors.mutedText)
                                                }
                                                IconButton(onClick = { onReportUser(person.userId, "Harassment / Spam") }) {
                                                    Icon(Icons.Outlined.Flag, contentDescription = "Report user", tint = Color(0xFFFF8888))
                                                }
                                            }
                                        }
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (!isFriend) {
                                                Button(
                                                    onClick = { onSendFriendRequest(person.userId, person.displayName) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                ) {
                                                    Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Add Friend")
                                                }
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    if (isFollowing) onUnfollowUser(person.userId)
                                                    else onFollowUser(person.userId, person.displayName)
                                                },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text(if (isFollowing) "Unfollow" else "Follow")
                                            }
                                            OutlinedButton(
                                                onClick = { onOpenChat(person.userId, person.displayName) },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text("Message")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "Friends" -> {
                        if (incomingRequests.isNotEmpty()) {
                            Text("Incoming Requests (${incomingRequests.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.emeraldGlow)
                            incomingRequests.forEach { req ->
                                Surface(shape = RoundedCornerShape(12.dp), color = colors.secondarySurface, border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.4f)), modifier = Modifier.fillMaxWidth()) {
                                    Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(req.fromName, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText, modifier = Modifier.weight(1f))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Button(onClick = { onRespondFriendRequest(req, true) }, colors = ButtonDefaults.buttonColors(containerColor = colors.emerald), modifier = Modifier.heightIn(min = 48.dp)) { Text("Accept") }
                                            OutlinedButton(onClick = { onRespondFriendRequest(req, false) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Reject") }
                                        }
                                    }
                                }
                            }
                        }
                        if (outgoingRequests.isNotEmpty()) {
                            Text("Sent Pending Requests (${outgoingRequests.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.gold)
                            outgoingRequests.forEach { req ->
                                Surface(shape = RoundedCornerShape(12.dp), color = colors.secondarySurface, border = BorderStroke(1.dp, colors.hairlineBorder), modifier = Modifier.fillMaxWidth()) {
                                    Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("To: ${req.toName}", style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
                                        OutlinedButton(onClick = { onCancelOrRemoveFriend(req.id, false) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
                                    }
                                }
                            }
                        }
                        Text("My Friends (${friendships.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                        if (friendships.isEmpty()) {
                            SocialInfoCard("No mutual friends yet. Send a friend request from Discover.")
                        } else {
                            friendships.forEach { fs ->
                                val peerUid = fs.participants.firstOrNull { it != currentUserUid }.orEmpty()
                                val peerName = if (fs.participants.firstOrNull() == peerUid) fs.userAName else fs.userBName
                                Surface(shape = RoundedCornerShape(12.dp), color = colors.secondarySurface, border = BorderStroke(1.dp, colors.hairlineBorder), modifier = Modifier.fillMaxWidth()) {
                                    Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(peerName.ifBlank { "Friend" }, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText, modifier = Modifier.weight(1f))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            OutlinedButton(onClick = { onOpenChat(peerUid, peerName) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Chat") }
                                            OutlinedButton(onClick = { onCancelOrRemoveFriend(fs.id, true) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Remove") }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "Following" -> {
                        if (pendingFollowApprovals.isNotEmpty()) {
                            Text("Pending Follow Requests (${pendingFollowApprovals.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.gold)
                            pendingFollowApprovals.forEach { f ->
                                Surface(shape = RoundedCornerShape(12.dp), color = colors.secondarySurface, border = BorderStroke(1.dp, colors.hairlineBorder), modifier = Modifier.fillMaxWidth()) {
                                    Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(f.followerName, style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
                                        Button(onClick = { onApproveFollow(f.id) }, colors = ButtonDefaults.buttonColors(containerColor = colors.emerald), modifier = Modifier.heightIn(min = 48.dp)) { Text("Approve") }
                                    }
                                }
                            }
                        }
                        Text("Following (${myFollowing.size}) · Followers (${myFollowers.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                        if (myFollowing.isEmpty()) {
                            SocialInfoCard("Follow Shorts creators to populate your Following feed.")
                        } else {
                            myFollowing.forEach { f ->
                                Surface(shape = RoundedCornerShape(12.dp), color = colors.secondarySurface, border = BorderStroke(1.dp, colors.hairlineBorder), modifier = Modifier.fillMaxWidth()) {
                                    Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("${f.targetName} (${f.status})", style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
                                        OutlinedButton(onClick = { onUnfollowUser(f.targetUid) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Unfollow") }
                                    }
                                }
                            }
                        }
                    }

                    "My Profile" -> {
                        Surface(shape = RoundedCornerShape(12.dp), color = colors.secondarySurface, border = BorderStroke(1.dp, colors.hairlineBorder), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Profile & Privacy Controls", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                                OutlinedTextField(value = editUsername, onValueChange = { editUsername = it.lowercase() }, label = { Text("Unique username (a-z, 0-9, _)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text("Display Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = editBio, onValueChange = { editBio = it }, label = { Text("Biography") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Private Account (approve followers)", style = MaterialTheme.typography.bodySmall, color = colors.primaryText)
                                    Switch(checked = editPrivate, onCheckedChange = { editPrivate = it })
                                }
                                Text("Who can message me", style = MaterialTheme.typography.labelLarge, color = colors.secondaryText)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MessagingPrivacy.entries.forEach { mp ->
                                        FilterChip(
                                            selected = editMsgPrivacy == mp.id,
                                            onClick = { editMsgPrivacy = mp.id },
                                            label = { Text(mp.label) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        onSaveProfile(editUsername, editName, editBio, editPrivate, MessagingPrivacy.fromId(editMsgPrivacy))
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_social_profile_button")
                                ) {
                                    Text("Save Profile & Privacy")
                                }
                            }
                        }

                        if (blockedUsers.isNotEmpty()) {
                            Text("Blocked Users (${blockedUsers.size})", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = Color(0xFFFF8888))
                            blockedUsers.forEach { b ->
                                Surface(shape = RoundedCornerShape(12.dp), color = colors.secondarySurface, border = BorderStroke(1.dp, colors.hairlineBorder), modifier = Modifier.fillMaxWidth()) {
                                    Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(b.blockedName, style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
                                        OutlinedButton(onClick = { onUnblockUser(b.blockedUid) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Unblock") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SocialInfoCard(text: String) {
    val colors = ZpwTheme.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.secondarySurface,
        border = BorderStroke(1.dp, colors.hairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(text, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText, modifier = Modifier.padding(16.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OfficialPagesAndPostsSection(
    officialPages: List<SocialPageDoc>,
    publishedPosts: List<SocialAiPostDoc>
) {
    val colors = ZpwTheme.colors
    val context = LocalContext.current

    fun openSafeHttps(url: String) {
        val valid = SocialUrlValidator.normalizeAndValidateHttpsUrl(url) ?: return
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(valid)))
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (officialPages.isNotEmpty()) {
            Text(
                text = "Official ZindaPakWatch Pages",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.emeraldGlow
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                officialPages.forEach { page ->
                    OutlinedButton(
                        onClick = { openSafeHttps(page.pageUrl) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("${page.platformEnum.displayName} · ${page.label}")
                    }
                }
            }
        }

        if (publishedPosts.isNotEmpty()) {
            Text(
                text = "Official Highlights",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.primaryText
            )
            publishedPosts.take(6).forEach { post ->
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
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${post.platformEnum.displayName} · ${post.pageLabel}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.emeraldGlow
                            )
                            if (post.aiGenerated) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = colors.emerald.copy(alpha = 0.2f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AutoAwesome,
                                            contentDescription = null,
                                            tint = colors.emeraldGlow,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = "AI-Published",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.emeraldGlow
                                        )
                                    }
                                }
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
                        OutlinedButton(
                            onClick = { openSafeHttps(post.sourcePageUrl) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(post.callToAction.ifBlank { "Visit Official Page" })
                        }
                    }
                }
            }
        }
    }
}

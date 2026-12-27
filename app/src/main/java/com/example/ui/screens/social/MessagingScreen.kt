package com.example.ui.screens.social

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.firebase.ConversationDoc
import com.example.data.firebase.MessageDoc
import com.example.ui.theme.ZpwTheme

@Composable
fun MessagingScreen(
    currentUserUid: String,
    conversations: List<ConversationDoc>,
    activeConversationId: String?,
    activeMessages: List<MessageDoc>,
    blockedUids: Set<String>,
    onBackClick: () -> Unit,
    onSelectConversation: (String?) -> Unit,
    onSendMessage: (conversationId: String, peerUid: String, text: String) -> Unit,
    isAdmin: Boolean = false,
    adminContactPolicyLabel: String = "",
    onOpenEcosystemRooms: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    BackHandler {
        if (activeConversationId != null) onSelectConversation(null) else onBackClick()
    }
    var draft by rememberSaveable { mutableStateOf("") }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var pinnedIds by rememberSaveable { mutableStateOf(setOf<String>()) }
    var localReactions by rememberSaveable { mutableStateOf(mapOf<String, String>()) }
    val activeConv = conversations.firstOrNull { it.id == activeConversationId }
    val peerUid = activeConv?.participantUids?.firstOrNull { it != currentUserUid }.orEmpty()
    val peerName = activeConv?.participantNames?.get(peerUid).orEmpty().ifBlank { "Member" }
    val isPeerBlocked = peerUid in blockedUids
    val filteredMessages = activeMessages.filter {
        searchQuery.isBlank() || it.text.contains(searchQuery.trim(), ignoreCase = true)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.primaryBackground)
            .statusBarsPadding()
    ) {
        Surface(color = colors.secondarySurface, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = { if (activeConversationId != null) onSelectConversation(null) else onBackClick() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.primaryText)
                    }
                    Column {
                        Text(
                            if (activeConv != null) peerName else "Private Messages",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.primaryText
                        )
                        Text(
                            if (isAdmin && adminContactPolicyLabel.isNotBlank()) {
                                "Admin Contact: $adminContactPolicyLabel"
                            } else {
                                "Participant-only encrypted transport"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.emeraldGlow
                        )
                    }
                }
                if (activeConv == null && onOpenEcosystemRooms != null) {
                    androidx.compose.material3.TextButton(
                        onClick = onOpenEcosystemRooms,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Group Rooms", color = colors.emeraldGlow)
                    }
                }
            }
        }

        if (activeConv == null) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (conversations.isEmpty()) {
                    Surface(shape = RoundedCornerShape(12.dp), color = colors.secondarySurface, border = BorderStroke(1.dp, colors.hairlineBorder), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "No private conversations yet. Start a chat from a friend or member in Community, or open Group Rooms.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    conversations.forEach { conv ->
                        val pUid = conv.participantUids.firstOrNull { it != currentUserUid }.orEmpty()
                        val pName = conv.participantNames[pUid].orEmpty().ifBlank { "Member" }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.secondarySurface,
                            border = BorderStroke(1.dp, colors.hairlineBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectConversation(conv.id) }
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(pName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                                Text(conv.lastMessagePreview.ifBlank { "Tap to open chat" }, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                            }
                        }
                    }
                }
            }
        } else {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search messages in this chat…") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
            val pinnedList = activeMessages.filter { it.id in pinnedIds }
            if (pinnedList.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = colors.emerald.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, colors.emeraldGlow.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                ) {
                    Text(
                        text = "Pinned: ${pinnedList.last().text}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.emeraldGlow,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filteredMessages.forEach { msg ->
                    val isMine = msg.senderUid == currentUserUid
                    val isPinned = msg.id in pinnedIds
                    val myReaction = localReactions[msg.id]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isMine) colors.emerald.copy(alpha = 0.28f) else colors.secondarySurface,
                            border = BorderStroke(1.dp, if (isPinned) colors.gold else if (isMine) colors.emeraldGlow.copy(alpha = 0.45f) else colors.hairlineBorder)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        buildString {
                                            append(msg.deliveryStatus)
                                            if (isPinned) append(" · pinned")
                                            if (!myReaction.isNullOrBlank()) append(" · $myReaction")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.mutedText
                                    )
                                    Text(
                                        text = if (isPinned) "Unpin" else "Pin",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.emeraldGlow,
                                        modifier = Modifier
                                            .heightIn(min = 24.dp)
                                            .clickable {
                                                pinnedIds = if (isPinned) pinnedIds - msg.id else pinnedIds + msg.id
                                            }
                                    )
                                    listOf("👍", "❤️").forEach { em ->
                                        Text(
                                            text = em,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.clickable {
                                                localReactions = localReactions + (msg.id to em)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (isPeerBlocked) {
                Surface(color = colors.secondarySurface, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Messaging unavailable because this user is blocked.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.gold,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.secondarySurface)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text("Write a private message…") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = {
                            if (draft.isNotBlank()) {
                                onSendMessage(activeConv.id, peerUid, draft)
                                draft = ""
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Send, contentDescription = "Send message", tint = colors.emeraldGlow)
                    }
                }
            }
        }
    }
}

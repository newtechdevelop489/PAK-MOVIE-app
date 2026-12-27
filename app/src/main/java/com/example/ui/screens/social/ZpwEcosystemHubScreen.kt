package com.example.ui.screens.social

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.firebase.CreatorAchievementItem
import com.example.data.firebase.GroupMessageDoc
import com.example.data.firebase.GroupPrivacyMode
import com.example.data.firebase.GroupRoomDoc
import com.example.data.firebase.PlatformEventDoc
import com.example.data.firebase.PlatformEventType
import com.example.data.firebase.ShortsSoundDoc
import com.example.data.firebase.SoundLicenseType
import com.example.data.firebase.TrendingHashtagItem
import com.example.ui.theme.ZpwTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ZpwEcosystemHubScreen(
    currentUserUid: String,
    isAdmin: Boolean,
    events: List<PlatformEventDoc>,
    eventReminderIds: Set<String>,
    sounds: List<ShortsSoundDoc>,
    favoriteSoundIds: Set<String>,
    groupRooms: List<GroupRoomDoc>,
    activeGroupRoomId: String?,
    activeGroupMessages: List<GroupMessageDoc>,
    trendingHashtags: List<TrendingHashtagItem>,
    creatorAchievements: List<CreatorAchievementItem>,
    onBackClick: () -> Unit,
    onCreateEvent: (title: String, description: String, type: PlatformEventType, startAtMs: Long, durationMins: Long, streamUrl: String) -> Unit,
    onDeleteEvent: (eventId: String) -> Unit,
    onToggleEventReminder: (PlatformEventDoc, Boolean) -> Unit,
    onPlayEventStream: (PlatformEventDoc) -> Unit,
    onAddSound: (title: String, audioUrl: String, duration: String, category: String, license: SoundLicenseType, attribution: String) -> Unit,
    onToggleFavoriteSound: (ShortsSoundDoc, Boolean) -> Unit,
    onCreateGroupRoom: (name: String, description: String, privacy: GroupPrivacyMode) -> Unit,
    onJoinGroupRoom: (roomId: String) -> Unit,
    onLeaveGroupRoom: (roomId: String) -> Unit,
    onDeleteGroupRoom: (roomId: String) -> Unit,
    onSelectGroupRoom: (roomId: String?) -> Unit,
    onSendGroupMessage: (roomId: String, text: String) -> Unit,
    onReactGroupMessage: (roomId: String, msgId: String, emoji: String) -> Unit,
    onReportGroupRoom: (roomId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    var selectedTab by rememberSaveable { mutableStateOf("Events") }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    BackHandler {
        if (selectedTab == "Rooms" && activeGroupRoomId != null) {
            onSelectGroupRoom(null)
        } else {
            onBackClick()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.primaryBackground)
            .statusBarsPadding()
    ) {
        // Header
        Surface(color = colors.secondarySurface, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (selectedTab == "Rooms" && activeGroupRoomId != null) {
                            onSelectGroupRoom(null)
                        } else {
                            onBackClick()
                        }
                    },
                    modifier = Modifier.testTag("ecosystem_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.primaryText)
                }
                Column {
                    Text(
                        text = "Events, Sounds & Rooms",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText
                    )
                    Text(
                        text = "Real-time Firestore · Premieres, Sounds, Group Chat & Trends",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.emeraldGlow
                    )
                }
            }
        }

        // Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "Events" to Icons.Outlined.Event,
                "Sounds" to Icons.Outlined.MusicNote,
                "Rooms" to Icons.Outlined.Groups,
                "Trends" to Icons.Outlined.TrendingUp
            ).forEach { (tab, icon) ->
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    label = { Text(tab) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.emeraldGlow.copy(alpha = 0.24f),
                        selectedLabelColor = colors.emeraldGlow,
                        selectedLeadingIconColor = colors.emeraldGlow
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("ecosystem_tab_${tab.lowercase(Locale.US)}")
                )
            }
        }

        when (selectedTab) {
            "Events" -> EventsTabContent(
                isAdmin = isAdmin,
                nowMs = nowMs,
                events = events,
                reminderIds = eventReminderIds,
                onCreateEvent = onCreateEvent,
                onDeleteEvent = onDeleteEvent,
                onToggleReminder = onToggleEventReminder,
                onPlayEventStream = onPlayEventStream,
                modifier = Modifier.weight(1f)
            )
            "Sounds" -> SoundsTabContent(
                sounds = sounds,
                favoriteSoundIds = favoriteSoundIds,
                onAddSound = onAddSound,
                onToggleFavorite = onToggleFavoriteSound,
                modifier = Modifier.weight(1f)
            )
            "Rooms" -> GroupRoomsTabContent(
                currentUserUid = currentUserUid,
                isAdmin = isAdmin,
                rooms = groupRooms,
                activeRoomId = activeGroupRoomId,
                messages = activeGroupMessages,
                onCreateRoom = onCreateGroupRoom,
                onJoinRoom = onJoinGroupRoom,
                onLeaveRoom = onLeaveGroupRoom,
                onDeleteRoom = onDeleteGroupRoom,
                onSelectRoom = onSelectGroupRoom,
                onSendMessage = onSendGroupMessage,
                onReactMessage = onReactGroupMessage,
                onReportRoom = onReportGroupRoom,
                modifier = Modifier.weight(1f)
            )
            "Trends" -> TrendsAndBadgesTabContent(
                trendingHashtags = trendingHashtags,
                achievements = creatorAchievements,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun EventsTabContent(
    isAdmin: Boolean,
    nowMs: Long,
    events: List<PlatformEventDoc>,
    reminderIds: Set<String>,
    onCreateEvent: (String, String, PlatformEventType, Long, Long, String) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onToggleReminder: (PlatformEventDoc, Boolean) -> Unit,
    onPlayEventStream: (PlatformEventDoc) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    var showCreate by remember { mutableStateOf(false) }
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = colors.elevatedSurface,
            border = BorderStroke(1.dp, colors.hairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Scheduled premieres and watch parties update live. Live video broadcasting requires an external HTTPS HLS stream URL (no simulated broadcasts on free tier).",
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondaryText,
                modifier = Modifier.padding(12.dp)
            )
        }

        if (isAdmin) {
            Button(
                onClick = { showCreate = true },
                colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldGlow, contentColor = colors.primaryBackground),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("events_create_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Schedule Premiere / Event")
            }
        }

        if (events.isEmpty()) {
            EmptyStateCard("No upcoming events or premieres scheduled yet.")
        } else {
            events.forEach { evt ->
                val isReminded = evt.id in reminderIds
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(evt.parsedType.label, style = MaterialTheme.typography.labelSmall, color = colors.emeraldGlow, fontWeight = FontWeight.Bold)
                            Text(evt.countdownLabel(nowMs), style = MaterialTheme.typography.labelMedium, color = colors.gold, fontWeight = FontWeight.Bold)
                        }
                        Text(evt.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                        if (evt.description.isNotBlank()) {
                            Text(evt.description, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                        }
                        Text(
                            "Starts: ${dateFmt.format(Date(evt.startAtMs))} · Host: ${evt.hostName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = { onToggleReminder(evt, isReminded) },
                                border = BorderStroke(1.dp, if (isReminded) colors.emeraldGlow else colors.hairlineBorder),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    if (isReminded) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsNone,
                                    contentDescription = null,
                                    tint = if (isReminded) colors.emeraldGlow else colors.primaryText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isReminded) "Reminder On" else "Remind Me", color = colors.primaryText)
                            }
                            if (evt.hasPlayableHttpsStream) {
                                Button(
                                    onClick = { onPlayEventStream(evt) },
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.emerald, contentColor = colors.primaryText),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Watch Stream")
                                }
                            }
                            if (isAdmin) {
                                IconButton(onClick = { onDeleteEvent(evt.id) }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete event", tint = Color(0xFFFF8A80))
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showCreate) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var streamUrl by remember { mutableStateOf("") }
        var hoursAhead by remember { mutableStateOf("2") }
        var type by remember { mutableStateOf(PlatformEventType.PREMIERE) }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            containerColor = colors.secondarySurface,
            title = { Text("Schedule Event", color = colors.primaryText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Event Title") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, maxLines = 3)
                    OutlinedTextField(value = hoursAhead, onValueChange = { hoursAhead = it.filter(Char::isDigit) }, label = { Text("Starts in (hours)") }, singleLine = true)
                    OutlinedTextField(value = streamUrl, onValueChange = { streamUrl = it }, label = { Text("Optional HTTPS HLS URL") }, singleLine = true)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PlatformEventType.entries.forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) }, modifier = Modifier.heightIn(min = 48.dp))
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val h = hoursAhead.toLongOrNull()?.coerceIn(0L, 720L) ?: 1L
                        onCreateEvent(title, desc, type, System.currentTimeMillis() + (h * 3_600_000L), 90L, streamUrl)
                        showCreate = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SoundsTabContent(
    sounds: List<ShortsSoundDoc>,
    favoriteSoundIds: Set<String>,
    onAddSound: (String, String, String, String, SoundLicenseType, String) -> Unit,
    onToggleFavorite: (ShortsSoundDoc, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    var query by rememberSaveable { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(sounds, query) {
        val q = query.trim().lowercase(Locale.US)
        if (q.isEmpty()) sounds else sounds.filter {
            it.title.lowercase(Locale.US).contains(q) ||
                it.creatorName.lowercase(Locale.US).contains(q) ||
                it.category.lowercase(Locale.US).contains(q)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search sounds, creators, categories…") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sounds_search_input")
        )
        Button(
            onClick = { showAddDialog = true },
            colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldGlow, contentColor = colors.primaryBackground),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("sounds_add_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Submit Original / Licensed Sound")
        }

        if (filtered.isEmpty()) {
            EmptyStateCard("No sounds published yet. Add an original or properly licensed sound to start the library.")
        } else {
            filtered.forEach { sound ->
                val isFav = sound.id in favoriteSoundIds
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(sound.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                            Text("By ${sound.creatorName} · ${sound.durationLabel} · ${sound.category}", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                            Text(
                                text = "${sound.parsedLicense.label} · ${sound.usageCount} Short(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sound.canReuseInShort) colors.emeraldGlow else colors.gold
                            )
                            if (sound.attributionNote.isNotBlank()) {
                                Text(sound.attributionNote, style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                            }
                        }
                        IconButton(onClick = { onToggleFavorite(sound, isFav) }) {
                            Icon(
                                if (isFav) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = if (isFav) "Remove favorite" else "Save favorite",
                                tint = if (isFav) colors.emeraldGlow else colors.primaryText
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var audioUrl by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Original") }
        var attribution by remember { mutableStateOf("") }
        var license by remember { mutableStateOf(SoundLicenseType.ORIGINAL_ONLY) }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = colors.secondarySurface,
            title = { Text("Add Sound (Copyright-Aware)", color = colors.primaryText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Sound Title") }, singleLine = true)
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true)
                    OutlinedTextField(value = audioUrl, onValueChange = { audioUrl = it }, label = { Text("Optional HTTPS Audio URL") }, singleLine = true)
                    OutlinedTextField(value = attribution, onValueChange = { attribution = it }, label = { Text("Rights / Attribution Note") }, maxLines = 2)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SoundLicenseType.entries.forEach { l ->
                            FilterChip(selected = license == l, onClick = { license = l }, label = { Text(l.label) }, modifier = Modifier.heightIn(min = 48.dp))
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddSound(title, audioUrl, "0:30", category, license, attribution)
                        showAddDialog = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun GroupRoomsTabContent(
    currentUserUid: String,
    isAdmin: Boolean,
    rooms: List<GroupRoomDoc>,
    activeRoomId: String?,
    messages: List<GroupMessageDoc>,
    onCreateRoom: (String, String, GroupPrivacyMode) -> Unit,
    onJoinRoom: (String) -> Unit,
    onLeaveRoom: (String) -> Unit,
    onDeleteRoom: (String) -> Unit,
    onSelectRoom: (String?) -> Unit,
    onSendMessage: (String, String) -> Unit,
    onReactMessage: (String, String, String) -> Unit,
    onReportRoom: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    var showCreate by remember { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    val activeRoom = rooms.firstOrNull { it.id == activeRoomId }

    if (activeRoom != null) {
        val isMember = currentUserUid in activeRoom.memberUids
        Column(modifier = modifier.fillMaxWidth()) {
            Surface(color = colors.elevatedSurface, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(activeRoom.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                        Text("${activeRoom.parsedPrivacy.label} · ${activeRoom.memberUids.size} members", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                    }
                    if (isMember && activeRoom.ownerUid != currentUserUid) {
                        TextButton(onClick = { onLeaveRoom(activeRoom.id); onSelectRoom(null) }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Leave", color = colors.gold)
                        }
                    }
                    IconButton(onClick = { onReportRoom(activeRoom.id) }) {
                        Icon(Icons.Outlined.Flag, contentDescription = "Report room", tint = colors.secondaryText)
                    }
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (messages.isEmpty()) {
                    EmptyStateCard("No messages in this room yet. Say hello!")
                } else {
                    messages.forEach { msg ->
                        val isMine = msg.senderUid == currentUserUid
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isMine) colors.emerald.copy(alpha = 0.24f) else colors.secondarySurface,
                            border = BorderStroke(1.dp, colors.hairlineBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(msg.senderName, style = MaterialTheme.typography.labelSmall, color = colors.emeraldGlow, fontWeight = FontWeight.Bold)
                                Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("👍", "❤️", "🔥").forEach { emoji ->
                                        val count = msg.reactions.values.count { it == emoji }
                                        TextButton(
                                            onClick = { onReactMessage(activeRoom.id, msg.id, emoji) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text(if (count > 0) "$emoji $count" else emoji)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (isMember) {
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
                        placeholder = { Text("Message ${activeRoom.name}…") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = {
                            if (draft.isNotBlank()) {
                                onSendMessage(activeRoom.id, draft)
                                draft = ""
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Send, contentDescription = "Send group message", tint = colors.emeraldGlow)
                    }
                }
            } else {
                Button(
                    onClick = { onJoinRoom(activeRoom.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Join Room to Chat")
                }
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(
            onClick = { showCreate = true },
            colors = ButtonDefaults.buttonColors(containerColor = colors.emeraldGlow, contentColor = colors.primaryBackground),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("rooms_create_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Create Group Room")
        }

        if (rooms.isEmpty()) {
            EmptyStateCard("No community rooms yet. Create one to start a group conversation.")
        } else {
            rooms.forEach { room ->
                val isMember = currentUserUid in room.memberUids
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.secondarySurface,
                    border = BorderStroke(1.dp, colors.hairlineBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectRoom(room.id) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(room.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                            Text("${room.parsedPrivacy.label} · ${room.memberUids.size} member(s)", style = MaterialTheme.typography.labelSmall, color = colors.emeraldGlow)
                            if (room.description.isNotBlank()) {
                                Text(room.description, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                            }
                            if (room.lastMessagePreview.isNotBlank()) {
                                Text("Latest: ${room.lastMessagePreview}", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                            }
                        }
                        if (isAdmin || room.ownerUid == currentUserUid) {
                            IconButton(onClick = { onDeleteRoom(room.id) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete room", tint = Color(0xFFFF8A80))
                            }
                        } else if (!isMember && room.parsedPrivacy == GroupPrivacyMode.PUBLIC_INVITE) {
                            OutlinedButton(onClick = { onJoinRoom(room.id) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Join", color = colors.primaryText)
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var privacy by remember { mutableStateOf(GroupPrivacyMode.FRIENDS_ONLY) }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            containerColor = colors.secondarySurface,
            title = { Text("Create Group Room", color = colors.primaryText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Room Name") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, maxLines = 2)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GroupPrivacyMode.entries.forEach { p ->
                            FilterChip(selected = privacy == p, onClick = { privacy = p }, label = { Text(p.label) }, modifier = Modifier.heightIn(min = 48.dp))
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateRoom(name, desc, privacy)
                        showCreate = false
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun TrendsAndBadgesTabContent(
    trendingHashtags: List<TrendingHashtagItem>,
    achievements: List<CreatorAchievementItem>,
    modifier: Modifier = Modifier
) {
    val colors = ZpwTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.hairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Trending Hashtags (Anti-Spam Verified)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                Text("Computed strictly from real published Shorts (max 2 counted posts per author per hashtag).", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                if (trendingHashtags.isEmpty()) {
                    Text("No hashtags in published Shorts yet. Add #tags to Shorts captions to populate live trends.", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                } else {
                    trendingHashtags.forEachIndexed { idx, tag ->
                        HorizontalDivider(color = colors.hairlineBorder)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("${idx + 1}. ${tag.tag}", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = colors.emeraldGlow)
                                Text("${tag.shortCount} Short(s) · ${tag.uniqueAuthors} creator(s) · ${tag.totalLikes} likes", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                            }
                            Text("Score ${tag.score}", style = MaterialTheme.typography.labelSmall, color = colors.primaryText)
                        }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.secondarySurface,
            border = BorderStroke(1.dp, colors.hairlineBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Creator Achievements (Verified · Non-Monetary)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                achievements.forEach { badge ->
                    val progress = (badge.currentValue.toFloat() / badge.targetValue.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(badge.title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = if (badge.unlocked) colors.emeraldGlow else colors.primaryText)
                            Text(if (badge.unlocked) "Unlocked" else "${badge.currentValue}/${badge.targetValue}", style = MaterialTheme.typography.labelSmall, color = if (badge.unlocked) colors.emeraldGlow else colors.secondaryText)
                        }
                        Text(badge.description, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                        LinearProgressIndicator(
                            progress = { progress },
                            color = if (badge.unlocked) colors.emeraldGlow else colors.emerald,
                            trackColor = colors.elevatedSurface,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun EmptyStateCard(message: String) {
    val colors = ZpwTheme.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.secondarySurface,
        border = BorderStroke(1.dp, colors.hairlineBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = colors.secondaryText,
            modifier = Modifier.padding(16.dp)
        )
    }
}

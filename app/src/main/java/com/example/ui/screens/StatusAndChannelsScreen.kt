package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AudienceMode
import com.example.model.Channel
import com.example.model.ChannelPost
import com.example.model.ContactRecord
import com.example.model.StatusStory
import com.example.ui.components.BiueAvatar
import com.example.ui.components.StatusShimmerOverlay3D
import com.example.ui.components.Tiltable3DCard
import com.example.ui.theme.BiueCobalt
import com.example.ui.theme.BiueCyan
import com.example.ui.theme.BiueMidnight
import com.example.ui.theme.BiueSurface
import com.example.ui.theme.BiueSurfaceBright
import com.example.ui.theme.BiueSurfaceElevated
import com.example.viewmodel.UiState

@Composable
fun StatusAndChannelsScreen(
    currentUserId: String,
    highQuality3D: Boolean,
    contactsState: UiState<List<ContactRecord>>,
    statusesState: UiState<List<StatusStory>>,
    channelsState: UiState<List<Channel>>,
    channelPostsState: UiState<List<ChannelPost>>,
    onPostStatus: (String, String, AudienceMode, List<String>, () -> Unit) -> Unit,
    onViewStatus: (String) -> Unit,
    onOpenChannel: (String?) -> Unit,
    onCreateChannel: (String, String, String, () -> Unit) -> Unit,
    onToggleJoinChannel: (Channel) -> Unit,
    onPostChannelBroadcast: (Channel, String, () -> Unit) -> Unit
) {
    var segmentIndex by remember { mutableIntStateOf(0) }
    var showCreateStatusDialog by remember { mutableStateOf(false) }
    var showCreateChannelDialog by remember { mutableStateOf(false) }
    var activeChannel by remember { mutableStateOf<Channel?>(null) }
    var viewingStory by remember { mutableStateOf<StatusStory?>(null) }

    val contacts = (contactsState as? UiState.Success)?.data.orEmpty()

    if (activeChannel != null) {
        BackHandler {
            activeChannel = null
            onOpenChannel(null)
        }
        ChannelDetailView(
            channel = activeChannel!!,
            currentUserId = currentUserId,
            posts = (channelPostsState as? UiState.Success)?.data.orEmpty(),
            onBack = {
                activeChannel = null
                onOpenChannel(null)
            },
            onSendBroadcast = { text ->
                onPostChannelBroadcast(activeChannel!!, text) {}
            }
        )
        return
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (segmentIndex == 0) showCreateStatusDialog = true else showCreateChannelDialog = true
                },
                containerColor = BiueCobalt,
                contentColor = Color.White,
                modifier = Modifier.testTag(if (segmentIndex == 0) "create_status_fab" else "create_channel_fab")
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = if (segmentIndex == 0) "Post 24h Status" else "Create Channel"
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = if (segmentIndex == 0) "3D Statuses (24h)" else "Broadcast Channels",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(top = 8.dp, bottom = 10.dp)
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = segmentIndex == 0,
                    onClick = { segmentIndex = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    modifier = Modifier.testTag("segment_statuses")
                ) {
                    Text("Statuses (24h)")
                }
                SegmentedButton(
                    selected = segmentIndex == 1,
                    onClick = { segmentIndex = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    modifier = Modifier.testTag("segment_channels")
                ) {
                    Text("Channels")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (segmentIndex == 0) {
                val stories = (statusesState as? UiState.Success)?.data.orEmpty()
                if (stories.isEmpty()) {
                    Surface(shape = RoundedCornerShape(20.dp), color = BiueSurface, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Filled.Visibility, contentDescription = null, tint = BiueCyan, modifier = Modifier.size(34.dp))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("No active 24h stories", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Post a 3D tiltable story and choose All Friends or Selected Friends.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 100.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(stories, key = { it.id }) { story ->
                            val gradient = when (story.accentTheme) {
                                "electric" -> listOf(Color(0xFF1D4ED8), Color(0xFF0284C7))
                                "aurora" -> listOf(Color(0xFF0F766E), Color(0xFF1E3A8A))
                                "midnight" -> listOf(Color(0xFF0F172A), Color(0xFF1E40AF))
                                else -> listOf(BiueCobalt, BiueMidnight)
                            }
                            Tiltable3DCard(
                                highQuality3D = highQuality3D,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(Brush.linearGradient(gradient))
                                    .clickable {
                                        viewingStory = story
                                        onViewStatus(story.id)
                                    }
                            ) {
                                StatusShimmerOverlay3D(
                                    modifier = Modifier.matchParentSize(),
                                    highQuality3D = highQuality3D
                                )
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            BiueAvatar(name = story.authorName, avatarPreset = "cyan", size = 38.dp)
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text(story.authorName, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                                Text(story.authorBiueUid, style = MaterialTheme.typography.labelSmall, color = BiueCyan)
                                            }
                                        }
                                        Surface(shape = RoundedCornerShape(999.dp), color = Color.Black.copy(alpha = 0.35f)) {
                                            Text(
                                                text = AudienceMode.safeValueOf(story.audienceMode).label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = story.caption,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.RemoveRedEye, contentDescription = null, tint = BiueCyan, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (highQuality3D) "${story.viewCount} views • Tap to open or drag to tilt in 3D" else "${story.viewCount} views • 2D Eco Mode",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                val channels = (channelsState as? UiState.Success)?.data.orEmpty()
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(channels, key = { it.id }) { channel ->
                        val isJoined = currentUserId in channel.memberUids
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = BiueSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    activeChannel = channel
                                    onOpenChannel(channel.id)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = BiueSurfaceBright,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.Campaign, contentDescription = null, tint = BiueCyan)
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(channel.title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                    Text("${channel.handle} • ${channel.memberCount} members", style = MaterialTheme.typography.labelSmall, color = BiueCyan)
                                    if (channel.description.isNotBlank()) {
                                        Text(
                                            channel.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                if (isJoined) {
                                    OutlinedButton(onClick = { onToggleJoinChannel(channel) }) {
                                        Text("Joined")
                                    }
                                } else {
                                    Button(onClick = { onToggleJoinChannel(channel) }) {
                                        Text("Join")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateStatusDialog) {
        CreateStatusDialog(
            contacts = contacts,
            onDismiss = { showCreateStatusDialog = false },
            onPublish = { caption, theme, mode, selectedIds ->
                onPostStatus(caption, theme, mode, selectedIds) {
                    showCreateStatusDialog = false
                }
            }
        )
    }

    if (showCreateChannelDialog) {
        CreateChannelDialog(
            onDismiss = { showCreateChannelDialog = false },
            onCreate = { title, desc, handle ->
                onCreateChannel(title, desc, handle) {
                    showCreateChannelDialog = false
                }
            }
        )
    }

    val activeStory = viewingStory
    if (activeStory != null) {
        val storyGradient = when (activeStory.accentTheme) {
            "electric" -> listOf(Color(0xFF1D4ED8), Color(0xFF0284C7))
            "aurora" -> listOf(Color(0xFF0F766E), Color(0xFF1E3A8A))
            "midnight" -> listOf(Color(0xFF0F172A), Color(0xFF1E40AF))
            else -> listOf(BiueCobalt, BiueMidnight)
        }
        AlertDialog(
            onDismissRequest = { viewingStory = null },
            title = { Text("${activeStory.authorName} • 24h Status") },
            text = {
                Tiltable3DCard(
                    highQuality3D = highQuality3D,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.linearGradient(storyGradient))
                ) {
                    StatusShimmerOverlay3D(
                        modifier = Modifier.matchParentSize(),
                        highQuality3D = highQuality3D
                    )
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(activeStory.authorBiueUid, style = MaterialTheme.typography.labelMedium, color = BiueCyan)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(activeStory.caption, style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "${activeStory.viewCount + 1} views • ${AudienceMode.safeValueOf(activeStory.audienceMode).label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewingStory = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ChannelDetailView(
    channel: Channel,
    currentUserId: String,
    posts: List<ChannelPost>,
    onBack: () -> Unit,
    onSendBroadcast: (String) -> Unit
) {
    var postText by remember { mutableStateOf("") }
    val isOwner = channel.ownerId == currentUserId

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(channel.title, style = MaterialTheme.typography.titleLarge, color = Color.White)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Groups, contentDescription = null, tint = BiueCyan, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("${channel.handle} • ${channel.memberCount} members", style = MaterialTheme.typography.labelSmall, color = BiueCyan)
                }
            }
        }

        if (isOwner) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = postText,
                    onValueChange = { postText = it },
                    placeholder = { Text("Broadcast announcement...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        val trimmed = postText.trim()
                        if (trimmed.isNotEmpty()) {
                            postText = ""
                            onSendBroadcast(trimmed)
                        }
                    }
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Broadcast", tint = BiueCyan)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        LazyColumn(
            contentPadding = PaddingValues(bottom = 90.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(posts, key = { it.id }) { post ->
                Surface(shape = RoundedCornerShape(16.dp), color = BiueSurfaceElevated, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(post.authorName, style = MaterialTheme.typography.labelMedium, color = BiueCyan)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(post.body, style = MaterialTheme.typography.bodyLarge, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateStatusDialog(
    contacts: List<ContactRecord>,
    onDismiss: () -> Unit,
    onPublish: (String, String, AudienceMode, List<String>) -> Unit
) {
    var caption by remember { mutableStateOf("") }
    var theme by remember { mutableStateOf("sapphire") }
    var audienceMode by remember { mutableStateOf(AudienceMode.ALL_FRIENDS) }
    var selectedFriendIds by remember { mutableStateOf(setOf<String>()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Post 24h 3D Status") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it.take(280) },
                    label = { Text("What's on your mind?") },
                    modifier = Modifier.fillMaxWidth().testTag("status_caption_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("sapphire", "electric", "aurora").forEach { t ->
                        FilterChip(
                            selected = theme == t,
                            onClick = { theme = t },
                            label = { Text(t.replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
                Text("Visibility:", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = audienceMode == AudienceMode.ALL_FRIENDS,
                        onClick = { audienceMode = AudienceMode.ALL_FRIENDS },
                        label = { Text("All Friends") }
                    )
                    FilterChip(
                        selected = audienceMode == AudienceMode.SELECTED_FRIENDS,
                        onClick = { audienceMode = AudienceMode.SELECTED_FRIENDS },
                        label = { Text("Selected") }
                    )
                }
                if (audienceMode == AudienceMode.SELECTED_FRIENDS) {
                    if (contacts.isEmpty()) {
                        Text("Add friends by UID first to select specific viewers.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        contacts.take(5).forEach { c ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        selectedFriendIds = if (c.contactUserId in selectedFriendIds) {
                                            selectedFriendIds - c.contactUserId
                                        } else {
                                            selectedFriendIds + c.contactUserId
                                        }
                                    }
                            ) {
                                Checkbox(
                                    checked = c.contactUserId in selectedFriendIds,
                                    onCheckedChange = { checked ->
                                        selectedFriendIds = if (checked) selectedFriendIds + c.contactUserId else selectedFriendIds - c.contactUserId
                                    }
                                )
                                Text(c.effectiveName, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onPublish(caption, theme, audienceMode, selectedFriendIds.toList()) },
                modifier = Modifier.testTag("publish_status_button")
            ) {
                Text("Publish")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun CreateChannelDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var handle by remember { mutableStateOf("@") }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Broadcast Channel") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("Channel Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it.take(40) },
                    label = { Text("@handle") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(280) },
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onCreate(title, description, handle) }) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

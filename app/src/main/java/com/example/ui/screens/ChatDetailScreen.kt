package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.model.ChatMessage
import com.example.model.ContactRecord
import com.example.model.Conversation
import com.example.model.WallpaperPreset
import com.example.ui.components.BiueAvatar
import com.example.ui.components.Floating3DEmojiBurst
import com.example.ui.theme.BiueCobalt
import com.example.ui.theme.BiueCyan
import com.example.ui.theme.BiueError
import com.example.ui.theme.BiueMidnight
import com.example.ui.theme.BiueObsidian
import com.example.ui.theme.BiueSurface
import com.example.ui.theme.BiueSurfaceElevated
import com.example.util.VoiceNotePlayer
import com.example.util.VoiceNoteRecorder
import com.example.viewmodel.UiState

@Composable
fun ChatDetailScreen(
    currentUserId: String,
    conversation: Conversation,
    contact: ContactRecord?,
    messagesState: UiState<List<ChatMessage>>,
    highQuality3D: Boolean,
    onBack: () -> Unit,
    onSendText: (String) -> Unit,
    onSendVoice: (String, Long) -> Unit,
    onReactMessage: (String, String) -> Unit,
    onStartCall: (String, String, Boolean) -> Unit,
    onSaveAlias: (String, String) -> Unit,
    onSaveLockPin: (String, Boolean, String) -> Unit,
    onSaveWallpaper: (String, String) -> Unit,
    onToggleMute: (String, Boolean) -> Unit,
    onAddGroupMemberByUid: (String) -> Unit,
    onUpdateGroupSettings: (String, String, Boolean) -> Unit
) {
    val context = LocalContext.current
    BackHandler { onBack() }

    var inputText by remember { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }
    var showAliasDialog by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showWallpaperDialog by remember { mutableStateOf(false) }
    var showGroupSettingsDialog by remember { mutableStateOf(false) }
    var activeBurstEmoji by remember { mutableStateOf<String?>(null) }
    var selectedMessageForReaction by remember { mutableStateOf<ChatMessage?>(null) }

    val recorder = remember { VoiceNoteRecorder(context) }
    val player = remember { VoiceNotePlayer() }
    var isRecording by remember { mutableStateOf(false) }
    var playingMessageId by remember { mutableStateOf<String?>(null) }
    var localVoiceFiles by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val micPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && recorder.startRecording()) {
            isRecording = true
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && contact != null) {
            onSaveWallpaper(contact.contactUserId, uri.toString())
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            recorder.cancel()
            player.stop()
        }
    }

    val title = if (conversation.convType == "direct" && contact != null) contact.effectiveName else conversation.title
    val wallpaperId = contact?.wallpaperId ?: WallpaperPreset.DEFAULT.id

    Box(modifier = Modifier.fillMaxSize()) {
        // Custom Chat Background Layer
        ChatWallpaperLayer(wallpaperId = wallpaperId, modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Top Bar
            Surface(
                color = BiueMidnight.copy(alpha = 0.88f),
                tonalElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("chat_detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    BiueAvatar(name = title, avatarPreset = contact?.avatarPreset ?: "cobalt", size = 40.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                        Text(
                            text = if (conversation.convType == "group") {
                                "${conversation.memberUids.size}/500 members"
                            } else {
                                contact?.contactBiueUid ?: "Direct 3D Chat"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = BiueCyan
                        )
                    }
                    IconButton(
                        onClick = {
                            onStartCall(title, contact?.contactBiueUid ?: "GROUP", false)
                        },
                        modifier = Modifier.testTag("voice_call_button")
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = "Voice Call", tint = BiueCyan)
                    }
                    IconButton(
                        onClick = {
                            onStartCall(title, contact?.contactBiueUid ?: "GROUP", true)
                        },
                        modifier = Modifier.testTag("video_call_button")
                    ) {
                        Icon(Icons.Filled.Videocam, contentDescription = "3D Video Call", tint = BiueCyan)
                    }
                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier.testTag("chat_options_menu_button")
                        ) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Chat Options", tint = Color.White)
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            if (contact != null) {
                                DropdownMenuItem(
                                    text = { Text("Set Friend Alias") },
                                    onClick = {
                                        menuExpanded = false
                                        showAliasDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (contact.chatLocked) "Manage Lock Chat PIN" else "Lock Chat with PIN") },
                                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        showPinDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Custom Chat Background") },
                                    leadingIcon = { Icon(Icons.Filled.Wallpaper, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        showWallpaperDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (contact.muted) "Unmute Notifications" else "Mute Chat") },
                                    onClick = {
                                        menuExpanded = false
                                        onToggleMute(contact.contactUserId, !contact.muted)
                                    }
                                )
                            }
                            if (conversation.convType == "group") {
                                DropdownMenuItem(
                                    text = { Text("Group Settings & Members (${conversation.memberUids.size}/500)") },
                                    onClick = {
                                        menuExpanded = false
                                        showGroupSettingsDialog = true
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Messages Thread
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val messages = (messagesState as? UiState.Success)?.data.orEmpty()
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        val isMine = msg.senderId == currentUserId
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                        ) {
                            Surface(
                                shape = RoundedCornerShape(
                                    topStart = 18.dp,
                                    topEnd = 18.dp,
                                    bottomStart = if (isMine) 18.dp else 4.dp,
                                    bottomEnd = if (isMine) 4.dp else 18.dp
                                ),
                                color = if (isMine) BiueCobalt.copy(alpha = 0.92f) else BiueSurfaceElevated.copy(alpha = 0.92f),
                                modifier = Modifier
                                    .widthIn(max = 290.dp)
                                    .clickable { selectedMessageForReaction = msg }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    if (!isMine && conversation.convType == "group") {
                                        Text(
                                            text = "${msg.senderName} • ${msg.senderBiueUid}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BiueCyan
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                    }
                                    if (msg.msgType == "voice") {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = {
                                                    val path = localVoiceFiles.values.lastOrNull()
                                                    val playing = player.playOrStop(path) {
                                                        playingMessageId = null
                                                    }
                                                    playingMessageId = if (playing) msg.id else null
                                                }
                                            ) {
                                                Icon(
                                                    if (playingMessageId == msg.id) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                                    contentDescription = "Play voice note",
                                                    tint = Color.White
                                                )
                                            }
                                            Text(
                                                text = "Voice Note • ${msg.voiceDurationSec}s",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color.White
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = msg.body,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = Color.White
                                        )
                                    }
                                    if (msg.reactionEmoji.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = BiueObsidian.copy(alpha = 0.55f)
                                        ) {
                                            Text(
                                                text = msg.reactionEmoji,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Floating3DEmojiBurst(
                    emoji = activeBurstEmoji,
                    highQuality3D = highQuality3D,
                    onFinished = { activeBurstEmoji = null }
                )
            }

            // Message Composer + Voice Recorder
            Surface(color = BiueMidnight.copy(alpha = 0.92f)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledIconButton(
                        onClick = {
                            if (isRecording) {
                                val (path, secs) = recorder.stopAndGetDurationSec()
                                isRecording = false
                                if (path != null) {
                                    localVoiceFiles = localVoiceFiles + (path to path)
                                }
                                onSendVoice("Voice message (${secs}s)", secs.toLong())
                            } else {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    if (recorder.startRecording()) isRecording = true
                                } else {
                                    micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (isRecording) BiueError else BiueSurfaceElevated
                        ),
                        modifier = Modifier.size(48.dp).testTag("voice_record_button")
                    ) {
                        Icon(
                            if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                            contentDescription = if (isRecording) "Stop and send voice note" else "Record voice note",
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(if (isRecording) "Recording voice note..." else "Message (10 tokens)...")
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledIconButton(
                        onClick = {
                            val text = inputText.trim()
                            if (text.isNotEmpty()) {
                                inputText = ""
                                onSendText(text)
                            }
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = BiueCobalt),
                        modifier = Modifier.size(48.dp).testTag("send_message_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.White)
                    }
                }
            }
        }
    }

    // 3D Emoji Reaction Picker
    val targetReactionMsg = selectedMessageForReaction
    if (targetReactionMsg != null) {
        AlertDialog(
            onDismissRequest = { selectedMessageForReaction = null },
            title = { Text("3D Emoji Reaction") },
            text = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf("💙", "🔥", "⚡", "😂", "👏").forEach { emoji ->
                        TextButton(
                            onClick = {
                                selectedMessageForReaction = null
                                activeBurstEmoji = emoji
                                onReactMessage(targetReactionMsg.id, emoji)
                            }
                        ) {
                            Text(emoji, style = MaterialTheme.typography.headlineMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedMessageForReaction = null }) { Text("Close") }
            }
        )
    }

    if (showAliasDialog && contact != null) {
        var alias by remember(contact) { mutableStateOf(contact.customAlias) }
        AlertDialog(
            onDismissRequest = { showAliasDialog = false },
            title = { Text("Friend Nickname / Alias") },
            text = {
                OutlinedTextField(
                    value = alias,
                    onValueChange = { alias = it.take(50) },
                    label = { Text("Custom Alias") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onSaveAlias(contact.contactUserId, alias)
                    showAliasDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAliasDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showPinDialog && contact != null) {
        var pin by remember(contact) { mutableStateOf(contact.chatPin) }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Lock Chat Passcode") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Set a 4-digit PIN to blur previews and lock this conversation.")
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin = it },
                        label = { Text("4-digit PIN") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveLockPin(contact.contactUserId, pin.length == 4, pin)
                    showPinDialog = false
                }) { Text("Enable Lock") }
            },
            dismissButton = {
                Row {
                    if (contact.chatLocked) {
                        TextButton(onClick = {
                            onSaveLockPin(contact.contactUserId, false, "")
                            showPinDialog = false
                        }) { Text("Remove Lock") }
                    }
                    TextButton(onClick = { showPinDialog = false }) { Text("Cancel") }
                }
            }
        )
    }

    if (showWallpaperDialog && contact != null) {
        AlertDialog(
            onDismissRequest = { showWallpaperDialog = false },
            title = { Text("Custom Chat Background") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WallpaperPreset.entries.forEach { preset ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = BiueSurfaceElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSaveWallpaper(contact.contactUserId, preset.id)
                                    showWallpaperDialog = false
                                }
                        ) {
                            Text(
                                text = preset.label,
                                modifier = Modifier.padding(14.dp),
                                color = Color.White
                            )
                        }
                    }
                    Button(
                        onClick = {
                            showWallpaperDialog = false
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Pick Custom Photo")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showWallpaperDialog = false }) { Text("Close") }
            }
        )
    }

    if (showGroupSettingsDialog && conversation.convType == "group") {
        var groupTitle by remember(conversation) { mutableStateOf(conversation.title) }
        var groupDesc by remember(conversation) { mutableStateOf(conversation.description) }
        var adminsOnly by remember(conversation) { mutableStateOf(conversation.adminsOnlyPost) }
        var addUid by remember { mutableStateOf("BLUE-") }

        AlertDialog(
            onDismissRequest = { showGroupSettingsDialog = false },
            title = { Text("Group Settings (${conversation.memberUids.size}/500)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = groupTitle,
                        onValueChange = { groupTitle = it.take(80) },
                        label = { Text("Group Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = groupDesc,
                        onValueChange = { groupDesc = it.take(280) },
                        label = { Text("Description") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Admins only post", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = adminsOnly, onCheckedChange = { adminsOnly = it })
                    }
                    OutlinedTextField(
                        value = addUid,
                        onValueChange = { addUid = it.uppercase().take(11) },
                        label = { Text("Invite Member by BLUE-UID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(onClick = { onAddGroupMemberByUid(addUid) }) {
                        Text("Add Member to Group")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateGroupSettings(groupTitle, groupDesc, adminsOnly)
                    showGroupSettingsDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showGroupSettingsDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ChatWallpaperLayer(wallpaperId: String, modifier: Modifier = Modifier) {
    when {
        wallpaperId == WallpaperPreset.NEBULA.id -> {
            Image(
                painter = painterResource(id = R.drawable.img_chat_wallpaper_nebula),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
        }
        wallpaperId == WallpaperPreset.PRISM.id -> {
            Image(
                painter = painterResource(id = R.drawable.img_chat_wallpaper_prism),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
        }
        wallpaperId == WallpaperPreset.AURORA.id -> {
            Box(
                modifier = modifier.background(
                    Brush.verticalGradient(listOf(Color(0xFF042F2E), Color(0xFF082F49), BiueObsidian))
                )
            )
        }
        wallpaperId.startsWith("content://") || wallpaperId.startsWith("http") -> {
            AsyncImage(
                model = wallpaperId,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
            Box(modifier = modifier.background(BiueObsidian.copy(alpha = 0.45f)))
        }
        else -> {
            Box(
                modifier = modifier.background(
                    Brush.verticalGradient(listOf(BiueMidnight, BiueObsidian))
                )
            )
        }
    }
}

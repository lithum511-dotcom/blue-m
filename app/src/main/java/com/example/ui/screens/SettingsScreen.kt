package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import com.example.model.AuthLog
import com.example.model.AutoReplyRule
import com.example.model.AvatarPrivacy
import com.example.model.BlockRecord
import com.example.model.RingtonePreset
import com.example.model.UserDevice
import com.example.model.UserProfile
import com.example.ui.components.BiueAvatar
import com.example.ui.components.UidBadgePill
import com.example.ui.theme.BiueCobalt
import com.example.ui.theme.BiueCyan
import com.example.ui.theme.BiueError
import com.example.ui.theme.BiueSurface
import com.example.ui.theme.BiueSurfaceElevated
import com.example.util.CallAlertHelper
import com.example.viewmodel.UiState

@Composable
fun SettingsScreen(
    profileState: UiState<UserProfile?>,
    devicesState: UiState<List<UserDevice>>,
    authLogsState: UiState<List<AuthLog>>,
    autoReplyRulesState: UiState<List<AutoReplyRule>>,
    blocksState: UiState<List<BlockRecord>>,
    highQuality3D: Boolean,
    notificationsEnabled: Boolean,
    ringtoneId: String,
    onCopyUid: () -> Unit,
    onSaveProfile: (String, String, String, AvatarPrivacy) -> Unit,
    onToggleHighQuality3D: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onSelectRingtone: (String) -> Unit,
    onTestRingingScreen: (Boolean) -> Unit,
    onSaveAwayMode: (Boolean, String) -> Unit,
    onDraftAwayWithAi: ((String) -> Unit) -> Unit,
    onAddAutoReplyRule: (String, String) -> Unit,
    onToggleAutoReplyRule: (String, Boolean) -> Unit,
    onDeleteAutoReplyRule: (String) -> Unit,
    onRevokeDevice: (String) -> Unit,
    onBlockUid: (String, String) -> Unit,
    onUnblockUser: (String) -> Unit,
    onGenerateBackupJson: () -> String,
    onRestoreBackupJson: (String) -> Unit,
    onOpenAutoBot: () -> Unit,
    onNotifyFeedback: (String) -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val profile = (profileState as? UiState.Success)?.data
    val devices = (devicesState as? UiState.Success)?.data.orEmpty()
    val authLogs = (authLogsState as? UiState.Success)?.data.orEmpty()
    val rules = (autoReplyRulesState as? UiState.Success)?.data.orEmpty()
    val blocks = (blocksState as? UiState.Success)?.data.orEmpty()

    var displayName by remember(profile?.displayName) { mutableStateOf(profile?.displayName.orEmpty()) }
    var bio by remember(profile?.bio) { mutableStateOf(profile?.bio.orEmpty()) }
    var avatarPreset by remember(profile?.avatarPreset) { mutableStateOf(profile?.avatarPreset ?: "cobalt") }
    var privacy by remember(profile?.avatarPrivacy) {
        mutableStateOf(AvatarPrivacy.safeValueOf(profile?.avatarPrivacy))
    }

    var awayEnabled by remember(profile?.awayModeEnabled) { mutableStateOf(profile?.awayModeEnabled ?: false) }
    var awayMsg by remember(profile?.awayMessage) { mutableStateOf(profile?.awayMessage.orEmpty()) }
    var ruleKeyword by remember { mutableStateOf("") }
    var ruleReply by remember { mutableStateOf("") }

    var blockUidInput by remember { mutableStateOf("BLUE-") }
    var blockReason by remember { mutableStateOf("") }

    val avatarPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            avatarPreset = uri.toString()
            onSaveProfile(displayName.ifBlank { "Biue User" }, bio, avatarPreset, privacy)
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        onToggleNotifications(granted)
        if (granted) {
            CallAlertHelper.showLocalNotification(context, "Biue Chat", "Notifications enabled for messages & 3D calls.")
        }
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                val json = onGenerateBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                onNotifyFeedback("Backup JSON exported successfully.")
            } catch (e: Exception) {
                onNotifyFeedback("Backup export failed: ${e.localizedMessage}")
            }
        }
    }

    val backupRestoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!content.isNullOrBlank()) {
                    onRestoreBackupJson(content)
                }
            } catch (e: Exception) {
                onNotifyFeedback("Restore failed: ${e.localizedMessage}")
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Settings & System", style = MaterialTheme.typography.headlineMedium)
        }

        // 1. Profile, Avatar Picker & Privacy
        item {
            SettingsCard(title = "Profile & Avatar Privacy", icon = Icons.Filled.AutoAwesome) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BiueAvatar(
                        name = displayName.ifBlank { "B" },
                        avatarPreset = avatarPreset,
                        size = 64.dp,
                        showHiddenMask = privacy == AvatarPrivacy.HIDDEN
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        UidBadgePill(biueUid = profile?.biueUid ?: "BLUE-...", onCopied = onCopyUid)
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = {
                                avatarPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.testTag("pick_avatar_button")
                        ) {
                            Text("Upload / Crop Avatar")
                        }
                    }
                }
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it.take(50) },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it.take(200) },
                    label = { Text("Bio") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Who can view my profile photo:", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AvatarPrivacy.entries.forEach { option ->
                        FilterChip(
                            selected = privacy == option,
                            onClick = { privacy = option },
                            label = { Text(option.label) }
                        )
                    }
                }
                Button(
                    onClick = { onSaveProfile(displayName, bio, avatarPreset, privacy) },
                    modifier = Modifier.fillMaxWidth().testTag("save_profile_button")
                ) {
                    Text("Save Profile & Privacy")
                }
            }
        }

        // 2. 3D Video Animation Settings
        item {
            SettingsCard(title = "3D Video Animation Engine", icon = Icons.Filled.ViewInAr) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (highQuality3D) "High Quality 3D" else "Battery Saver 2D",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                        Text(
                            "Controls 3D icosahedron shaders, spatial voice rings, card tilt & emoji bursts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = highQuality3D,
                        onCheckedChange = onToggleHighQuality3D,
                        modifier = Modifier.testTag("toggle_3d_animation_switch")
                    )
                }
            }
        }

        // 3. Call Ringing System
        item {
            SettingsCard(title = "Call Ringing System", icon = Icons.Filled.PhoneInTalk) {
                RingtonePreset.entries.forEach { preset ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onSelectRingtone(preset.id) }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(preset.label, style = MaterialTheme.typography.titleSmall, color = Color.White)
                            Text(preset.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = if (ringtoneId == preset.id) "ACTIVE" else "Select",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (ringtoneId == preset.id) BiueCyan else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onTestRingingScreen(false) },
                        modifier = Modifier.weight(1f).testTag("test_voice_ring_button")
                    ) {
                        Text("Test Voice Ring")
                    }
                    Button(
                        onClick = { onTestRingingScreen(true) },
                        modifier = Modifier.weight(1f).testTag("test_video_ring_button")
                    ) {
                        Text("Test 3D Video Ring")
                    }
                }
            }
        }

        // 4. Notification System
        item {
            SettingsCard(title = "Notification System", icon = Icons.Filled.Notifications) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Push & Local Alerts", style = MaterialTheme.typography.titleSmall, color = Color.White)
                        Text("Notify on messages, incoming 3D calls & UID events", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = notificationsEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onToggleNotifications(enabled)
                            }
                        }
                    )
                }
                OutlinedButton(
                    onClick = {
                        val shown = CallAlertHelper.showLocalNotification(
                            context,
                            "Biue Chat",
                            "Sample encrypted message alert from ${profile?.biueUid ?: "BLUE-BOT"}"
                        )
                        if (!shown && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else if (shown) {
                            onNotifyFeedback("Test notification dispatched.")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Send Test Notification")
                }
            }
        }

        // 5. Auto Chat & Auto Bot System
        item {
            SettingsCard(title = "Auto Chat & Auto Bot", icon = Icons.Filled.AutoAwesome) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Away Mode Auto-Reply", style = MaterialTheme.typography.titleSmall, color = Color.White)
                    Switch(
                        checked = awayEnabled,
                        onCheckedChange = {
                            awayEnabled = it
                            onSaveAwayMode(it, awayMsg)
                        }
                    )
                }
                OutlinedTextField(
                    value = awayMsg,
                    onValueChange = { awayMsg = it.take(240) },
                    label = { Text("Away Message") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            onDraftAwayWithAi { drafted ->
                                awayMsg = drafted
                                onSaveAwayMode(awayEnabled, drafted)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("AI Draft")
                    }
                    Button(
                        onClick = { onSaveAwayMode(awayEnabled, awayMsg) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save Away")
                    }
                }

                Text("Keyword Auto-Reply Rules:", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = ruleKeyword,
                        onValueChange = { ruleKeyword = it.take(40) },
                        label = { Text("Keyword") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = ruleReply,
                        onValueChange = { ruleReply = it.take(300) },
                        label = { Text("Reply") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                }
                OutlinedButton(
                    onClick = {
                        onAddAutoReplyRule(ruleKeyword, ruleReply)
                        ruleKeyword = ""
                        ruleReply = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Add Keyword Rule")
                }

                rules.forEach { rule ->
                    Surface(shape = RoundedCornerShape(12.dp), color = BiueSurfaceElevated, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("\"${rule.keyword}\" -> ${rule.replyText}", style = MaterialTheme.typography.bodySmall, color = Color.White)
                            }
                            Switch(checked = rule.enabled, onCheckedChange = { onToggleAutoReplyRule(rule.id, it) })
                            IconButton(onClick = { onDeleteAutoReplyRule(rule.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete rule", tint = BiueError)
                            }
                        }
                    }
                }

                Button(
                    onClick = onOpenAutoBot,
                    colors = ButtonDefaults.buttonColors(containerColor = BiueCobalt),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Open Biue Auto Bot Console")
                }
            }
        }

        // 6. Linked Devices & Auth Logs
        item {
            SettingsCard(title = "Linked Devices (${devices.size})", icon = Icons.Filled.Devices) {
                devices.forEach { device ->
                    Surface(shape = RoundedCornerShape(12.dp), color = BiueSurfaceElevated, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(device.deviceName, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                Text(device.platform, style = MaterialTheme.typography.bodySmall, color = BiueCyan)
                            }
                            TextButton(onClick = { onRevokeDevice(device.id) }) {
                                Text("Revoke", color = BiueError)
                            }
                        }
                    }
                }
                if (authLogs.isNotEmpty()) {
                    Text("Recent Auth & UID Logs:", style = MaterialTheme.typography.labelLarge)
                    authLogs.take(4).forEach { log ->
                        Text(
                            "• ${log.eventType} (${log.biueUid}) on ${log.deviceLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // 7. Backup & Restore System
        item {
            SettingsCard(title = "Backup & Restore (JSON)", icon = Icons.Filled.Backup) {
                Text(
                    "Export your chat metadata, contacts, auto-reply rules, and 3D preferences to JSON.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { backupExportLauncher.launch("biue_chat_backup.json") },
                        modifier = Modifier.weight(1f).testTag("export_backup_button")
                    ) {
                        Text("Export JSON")
                    }
                    OutlinedButton(
                        onClick = { backupRestoreLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.weight(1f).testTag("restore_backup_button")
                    ) {
                        Text("Restore JSON")
                    }
                }
            }
        }

        // 8. Ban & Block UID System
        item {
            SettingsCard(title = "Ban & Block UIDs", icon = Icons.Filled.Block) {
                OutlinedTextField(
                    value = blockUidInput,
                    onValueChange = { blockUidInput = it.uppercase().take(11) },
                    label = { Text("Block UID (BLUE-XXXXXX)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = blockReason,
                    onValueChange = { blockReason = it.take(160) },
                    label = { Text("Reason (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onBlockUid(blockUidInput, blockReason)
                        blockUidInput = "BLUE-"
                        blockReason = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BiueError),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Block / Restrict UID")
                }
                blocks.forEach { b ->
                    Surface(shape = RoundedCornerShape(12.dp), color = BiueSurfaceElevated, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(b.blockedBiueUid, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                Text(b.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { onUnblockUser(b.blockedUserId) }) {
                                Text("Unblock", color = BiueCyan)
                            }
                        }
                    }
                }
            }
        }

        // Sign Out
        item {
            OutlinedButton(
                onClick = {
                    signOutBiueUser(credentialManager, scope, onSignOutComplete = onSignedOut)
                },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = BiueError),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = BiueSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = BiueCyan, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White)
            }
            content()
        }
    }
}

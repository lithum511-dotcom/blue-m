package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Token
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ContactRecord
import com.example.model.Conversation
import com.example.model.UserProfile
import com.example.ui.components.BiueAvatar
import com.example.ui.components.PinUnlockDialog
import com.example.ui.components.TokenGateBanner
import com.example.ui.components.UidBadgePill
import com.example.ui.theme.BiueCobalt
import com.example.ui.theme.BiueCyan
import com.example.ui.theme.BiueSurface
import com.example.ui.theme.BiueSurfaceElevated
import com.example.viewmodel.UiState

@Composable
fun ChatsScreen(
    currentUserId: String,
    profileState: UiState<UserProfile?>,
    contactsState: UiState<List<ContactRecord>>,
    conversationsState: UiState<List<Conversation>>,
    unlockedChatIds: Set<String>,
    onCopyUidFeedback: () -> Unit,
    onOpenConversation: (Conversation) -> Unit,
    onUnlockConversation: (String) -> Unit,
    onOpenAutoBot: () -> Unit,
    onOpenWallet: () -> Unit,
    onAddFriendByUid: (String, String, () -> Unit) -> Unit,
    onCreateGroup: (String, String, List<String>, Boolean, () -> Unit) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var showAddFriendDialog by remember { mutableStateOf(false) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var pendingUnlockConv by remember { mutableStateOf<Pair<Conversation, ContactRecord>?>(null) }

    val profile = (profileState as? UiState.Success)?.data
    val contacts = (contactsState as? UiState.Success)?.data.orEmpty()
    val contactByUserId = remember(contacts) { contacts.associateBy { it.contactUserId } }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SmallFloatingActionButton(
                    onClick = { showCreateGroupDialog = true },
                    containerColor = BiueSurfaceElevated,
                    contentColor = BiueCyan,
                    modifier = Modifier.testTag("create_group_fab")
                ) {
                    Icon(Icons.Filled.GroupAdd, contentDescription = "Create group (up to 500 members)")
                }
                FloatingActionButton(
                    onClick = { showAddFriendDialog = true },
                    containerColor = BiueCobalt,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("add_friend_uid_fab")
                ) {
                    Icon(Icons.Filled.PersonAdd, contentDescription = "Add friend by UID")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            // Header with UID & Wallet pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Chats", style = MaterialTheme.typography.headlineMedium)
                    if (profile != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        UidBadgePill(biueUid = profile.biueUid, onCopied = onCopyUidFeedback)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = BiueSurfaceElevated,
                    modifier = Modifier
                        .clickable { onOpenWallet() }
                        .testTag("header_token_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Token, contentDescription = "Tokens", tint = BiueCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${profile?.tokenBalance ?: 0L}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                }
            }

            if (profile != null && profile.tokenBalance < 10L) {
                TokenGateBanner(tokenBalance = profile.tokenBalance, onOpenWallet = onOpenWallet)
                Spacer(modifier = Modifier.height(10.dp))
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search chats, aliases, or groups...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chat_search_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Pinned Auto Bot Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = BiueSurfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenAutoBot() }
                    .testTag("auto_bot_entry_card")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = BiueCobalt,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = "Biue Auto Bot", tint = Color.White)
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Biue Auto Bot", style = MaterialTheme.typography.titleMedium, color = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(shape = RoundedCornerShape(8.dp), color = BiueCyan.copy(alpha = 0.2f)) {
                                Text(
                                    "AI & SYSTEM",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BiueCyan,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            "UID issuance, /tokens help, smart replies & Gemini assistant",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            when (conversationsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = BiueCyan)
                    }
                }
                is UiState.Error -> {
                    Surface(shape = RoundedCornerShape(16.dp), color = BiueSurface, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = conversationsState.message,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                is UiState.Success -> {
                    val list = conversationsState.data.filter { conv ->
                        val peerId = conv.memberUids.firstOrNull { it != currentUserId }
                        val contact = peerId?.let { contactByUserId[it] }
                        val title = if (conv.convType == "direct" && contact != null) contact.effectiveName else conv.title
                        searchQuery.isBlank() || title.contains(searchQuery, ignoreCase = true) ||
                            conv.lastMessagePreview.contains(searchQuery, ignoreCase = true)
                    }

                    if (list.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = BiueSurface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = BiueCyan, modifier = Modifier.size(36.dp))
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("No chats yet", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    "Tap the + button to add a friend by their BLUE-XXXXXX UID or start a 500-member group.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 100.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(list, key = { it.id }) { conv ->
                                val peerId = conv.memberUids.firstOrNull { it != currentUserId }
                                val contact = peerId?.let { contactByUserId[it] }
                                val isLocked = contact?.chatLocked == true &&
                                    contact.chatPin.isNotBlank() &&
                                    conv.id !in unlockedChatIds
                                val displayName = if (conv.convType == "direct" && contact != null) {
                                    contact.effectiveName
                                } else {
                                    conv.title
                                }

                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = BiueSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (isLocked && contact != null) {
                                                pendingUnlockConv = conv to contact
                                            } else {
                                                onOpenConversation(conv)
                                            }
                                        }
                                        .testTag("chat_item_${conv.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        BiueAvatar(
                                            name = displayName,
                                            avatarPreset = contact?.avatarPreset ?: "cobalt",
                                            size = 48.dp,
                                            showHiddenMask = isLocked
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = displayName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (conv.convType == "group") {
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = BiueSurfaceElevated
                                                    ) {
                                                        Text(
                                                            "${conv.memberUids.size}/500",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = BiueCyan,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                if (contact?.muted == true) {
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Icon(
                                                        Icons.Filled.NotificationsOff,
                                                        contentDescription = "Muted",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                                if (isLocked) {
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Icon(
                                                        Icons.Filled.Lock,
                                                        contentDescription = "Locked chat",
                                                        tint = BiueCyan,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                text = if (isLocked) "Locked chat preview hidden" else conv.lastMessagePreview,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = if (isLocked) Modifier.blur(6.dp) else Modifier
                                            )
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

    if (showAddFriendDialog) {
        AddFriendByUidDialog(
            onDismiss = { showAddFriendDialog = false },
            onConfirm = { uid, alias ->
                onAddFriendByUid(uid, alias) { showAddFriendDialog = false }
            }
        )
    }

    if (showCreateGroupDialog) {
        CreateGroupDialog(
            contacts = contacts,
            onDismiss = { showCreateGroupDialog = false },
            onConfirm = { title, desc, selectedIds, adminsOnly ->
                onCreateGroup(title, desc, selectedIds, adminsOnly) { showCreateGroupDialog = false }
            }
        )
    }

    val unlockTarget = pendingUnlockConv
    if (unlockTarget != null) {
        PinUnlockDialog(
            title = unlockTarget.second.effectiveName,
            expectedPin = unlockTarget.second.chatPin,
            onDismiss = { pendingUnlockConv = null },
            onUnlocked = {
                val conv = unlockTarget.first
                pendingUnlockConv = null
                onUnlockConversation(conv.id)
                onOpenConversation(conv)
            }
        )
    }
}

@Composable
private fun AddFriendByUidDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var uidInput by remember { mutableStateOf("BLUE-") }
    var aliasInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Friend by UID") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Connect strictly using your friend's BLUE-XXXXXX UID.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = uidInput,
                    onValueChange = { uidInput = it.uppercase().take(11) },
                    label = { Text("Friend UID (BLUE-XXXXXX)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("add_friend_uid_input")
                )
                OutlinedTextField(
                    value = aliasInput,
                    onValueChange = { aliasInput = it.take(50) },
                    label = { Text("Nickname / Alias (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("add_friend_alias_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(uidInput, aliasInput) },
                modifier = Modifier.testTag("confirm_add_friend_button")
            ) {
                Text("Connect")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun CreateGroupDialog(
    contacts: List<ContactRecord>,
    onDismiss: () -> Unit,
    onConfirm: (String, String, List<String>, Boolean) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var adminsOnly by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Group (Max 500 Members)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("Group Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("group_name_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(280) },
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Admins only can post", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = adminsOnly, onCheckedChange = { adminsOnly = it })
                }
                if (contacts.isNotEmpty()) {
                    Text("Select initial friends:", style = MaterialTheme.typography.labelLarge)
                    contacts.take(6).forEach { c ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedIds = if (c.contactUserId in selectedIds) {
                                        selectedIds - c.contactUserId
                                    } else {
                                        selectedIds + c.contactUserId
                                    }
                                }
                        ) {
                            Checkbox(
                                checked = c.contactUserId in selectedIds,
                                onCheckedChange = { checked ->
                                    selectedIds = if (checked) selectedIds + c.contactUserId else selectedIds - c.contactUserId
                                }
                            )
                            Text("${c.effectiveName} (${c.contactBiueUid})", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, description, selectedIds.toList(), adminsOnly) },
                modifier = Modifier.testTag("confirm_create_group_button")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

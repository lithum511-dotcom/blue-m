package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AutoBotRepository
import com.example.data.BiueRepository
import com.example.data.PreferencesStore
import com.example.ui.components.BiueSplashScreen
import com.example.ui.components.BiueVideoCallStage
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.AutoBotScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatusAndChannelsScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.BiueChatTheme
import com.example.ui.theme.BiueMidnight
import com.example.ui.theme.BiueObsidian
import com.example.util.configureAppCheck
import com.example.viewmodel.BiueViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check before UI, ViewModels, or Firebase operations
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            BiueChatTheme(darkTheme = true) {
                BiueChatRoot()
            }
        }
    }
}

@Composable
private fun BiueChatRoot() {
    val context = LocalContext.current
    val prefsStore = remember(context) { PreferencesStore(context.applicationContext) }
    val preAuthPrefs by prefsStore.prefsFlow.collectAsStateWithLifecycle(initialValue = com.example.data.LocalAppPrefs())

    var showSplash by remember { mutableStateOf(true) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (showSplash) {
        BiueSplashScreen(
            highQuality3D = preAuthPrefs.highQuality3D,
            onFinished = { showSplash = false }
        )
        return
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            highQuality3D = preAuthPrefs.highQuality3D,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            BiueAuthenticatedShell(currentUserId = user.uid)
        }
    }
}

@Composable
private fun BiueAuthenticatedShell(currentUserId: String) {
    val vm: BiueViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                BiueViewModel(
                    repository = BiueRepository(db),
                    autoBotRepo = AutoBotRepository(),
                    prefsStore = PreferencesStore(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val profileState by vm.profileState.collectAsStateWithLifecycle()
    val contactsState by vm.contactsState.collectAsStateWithLifecycle()
    val conversationsState by vm.conversationsState.collectAsStateWithLifecycle()
    val statusesState by vm.statusesState.collectAsStateWithLifecycle()
    val channelsState by vm.channelsState.collectAsStateWithLifecycle()
    val activeChannelPostsState by vm.activeChannelPostsState.collectAsStateWithLifecycle()
    val linkProgressState by vm.linkProgressState.collectAsStateWithLifecycle()
    val transactionsState by vm.tokenTransactionsState.collectAsStateWithLifecycle()
    val devicesState by vm.devicesState.collectAsStateWithLifecycle()
    val authLogsState by vm.authLogsState.collectAsStateWithLifecycle()
    val autoReplyRulesState by vm.autoReplyRulesState.collectAsStateWithLifecycle()
    val blocksState by vm.blocksState.collectAsStateWithLifecycle()
    val localPrefs by vm.localPrefs.collectAsStateWithLifecycle()
    val activeConvId by vm.activeConversationId.collectAsStateWithLifecycle()
    val activeMessagesState by vm.activeMessagesState.collectAsStateWithLifecycle()
    val unlockedChatIds by vm.unlockedChatIds.collectAsStateWithLifecycle()
    val activeCall by vm.activeCallSession.collectAsStateWithLifecycle()
    val feedback by vm.feedbackMessage.collectAsStateWithLifecycle()
    val tokenGatePrompt by vm.tokenGatePromptVisible.collectAsStateWithLifecycle()
    val autoBotMessages by vm.autoBotMessages.collectAsStateWithLifecycle()
    val autoBotBusy by vm.autoBotBusy.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showAutoBotSubscreen by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedback) {
        val msg = feedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearFeedback()
        }
    }

    // Full-screen 3D Video Call Stage / Ringing Screen
    val callSession = activeCall
    if (callSession != null) {
        BiueVideoCallStage(
            session = callSession,
            ringtoneId = localPrefs.ringtoneId,
            highQuality3D = localPrefs.highQuality3D,
            onAcceptCall = { vm.acceptIncomingCall() },
            onEndCall = { vm.endCall() }
        )
        return
    }

    // Dedicated Auto Bot Subscreen
    if (showAutoBotSubscreen) {
        AutoBotScreen(
            messages = autoBotMessages,
            isBusy = autoBotBusy,
            onSendCommandOrPrompt = { vm.sendAutoBotMessage(it) },
            onBack = { showAutoBotSubscreen = false }
        )
        return
    }

    // Direct / Group Conversation Detail Screen
    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val activeConversation = conversations.firstOrNull { it.id == activeConvId }
    if (activeConversation != null) {
        val contacts = (contactsState as? UiState.Success)?.data.orEmpty()
        val peerId = activeConversation.memberUids.firstOrNull { it != currentUserId }
        val peerContact = peerId?.let { id -> contacts.firstOrNull { it.contactUserId == id } }
        ChatDetailScreen(
            currentUserId = currentUserId,
            conversation = activeConversation,
            contact = peerContact,
            messagesState = activeMessagesState,
            highQuality3D = localPrefs.highQuality3D,
            onBack = { vm.openConversation(null) },
            onSendText = { text -> vm.sendMessage(activeConversation, "text", text) },
            onSendVoice = { body, secs -> vm.sendMessage(activeConversation, "voice", body, secs) },
            onReactMessage = { msgId, emoji -> vm.reactToMessage(activeConversation.id, msgId, emoji) },
            onStartCall = { name, uid, isVideo -> vm.startCall(activeConversation, name, uid, isVideo) },
            onSaveAlias = { contactId, alias -> vm.updateContactAlias(contactId, alias) },
            onSaveLockPin = { contactId, locked, pin -> vm.updateChatLock(contactId, locked, pin) },
            onSaveWallpaper = { contactId, wallId -> vm.updateChatWallpaper(contactId, wallId) },
            onToggleMute = { contactId, muted -> vm.toggleMuteContact(contactId, muted) },
            onAddGroupMemberByUid = { uid -> vm.addGroupMemberByUid(activeConversation.id, uid) },
            onUpdateGroupSettings = { title, desc, adminsOnly ->
                vm.updateGroupSettings(activeConversation.id, title, desc, adminsOnly)
            }
        )
        return
    }

    val navItems = listOf(
        Triple("Chats", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
        Triple("Stories", Icons.Filled.ViewCarousel, Icons.Outlined.ViewCarousel),
        Triple("Wallet", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
        Triple("AutoBot", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
        Triple("Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BiueMidnight, BiueObsidian)))
    ) {
        val useNavRail = maxWidth >= 600.dp
        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail) {
                NavigationRail(
                    containerColor = BiueMidnight,
                    modifier = Modifier.statusBarsPadding().navigationBarsPadding()
                ) {
                    navItems.forEachIndexed { idx, (label, filled, outlined) ->
                        NavigationRailItem(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            icon = { Icon(if (selectedTab == idx) filled else outlined, contentDescription = label) },
                            label = { Text(label) }
                        )
                    }
                }
            }

            Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(containerColor = BiueMidnight) {
                            navItems.forEachIndexed { idx, (label, filled, outlined) ->
                                NavigationBarItem(
                                    selected = selectedTab == idx,
                                    onClick = { selectedTab = idx },
                                    icon = { Icon(if (selectedTab == idx) filled else outlined, contentDescription = label) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("nav_tab_${label.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    when (selectedTab) {
                        0 -> ChatsScreen(
                            currentUserId = currentUserId,
                            profileState = profileState,
                            contactsState = contactsState,
                            conversationsState = conversationsState,
                            unlockedChatIds = unlockedChatIds,
                            onCopyUidFeedback = { vm.notifyMessage("Copied your BLUE UID!") },
                            onOpenConversation = { conv -> vm.openConversation(conv.id) },
                            onUnlockConversation = { convId -> vm.markChatUnlocked(convId) },
                            onOpenAutoBot = { selectedTab = 3 },
                            onOpenWallet = { selectedTab = 2 },
                            onAddFriendByUid = { uid, alias, done -> vm.addFriendByUid(uid, alias, done) },
                            onCreateGroup = { title, desc, members, adminsOnly, done ->
                                vm.createGroup(title, desc, members, adminsOnly, done)
                            }
                        )
                        1 -> StatusAndChannelsScreen(
                            currentUserId = currentUserId,
                            highQuality3D = localPrefs.highQuality3D,
                            contactsState = contactsState,
                            statusesState = statusesState,
                            channelsState = channelsState,
                            channelPostsState = activeChannelPostsState,
                            onPostStatus = { caption, theme, mode, selectedIds, done ->
                                vm.postStatus(caption, theme, mode, selectedIds, done)
                            },
                            onViewStatus = { vm.markStatusViewed(it) },
                            onOpenChannel = { vm.openChannel(it) },
                            onCreateChannel = { title, desc, handle, done ->
                                vm.createChannel(title, desc, handle, done)
                            },
                            onToggleJoinChannel = { vm.toggleJoinChannel(it) },
                            onPostChannelBroadcast = { channel, body, done ->
                                vm.postChannelBroadcast(channel, body, done)
                            }
                        )
                        2 -> WalletScreen(
                            profileState = profileState,
                            linkProgressState = linkProgressState,
                            transactionsState = transactionsState,
                            devTestVerify = localPrefs.devTestVerifyEnabled,
                            highQuality3D = localPrefs.highQuality3D,
                            onToggleDevTestVerify = { vm.setDevTestVerify(it) },
                            onMarkLinkDone = { vm.markRewardLinkDone(it) },
                            onClaim500kTokens = { vm.claim500kTokens() }
                        )
                        3 -> AutoBotScreen(
                            messages = autoBotMessages,
                            isBusy = autoBotBusy,
                            onSendCommandOrPrompt = { vm.sendAutoBotMessage(it) },
                            onBack = { selectedTab = 0 }
                        )
                        4 -> SettingsScreen(
                            profileState = profileState,
                            devicesState = devicesState,
                            authLogsState = authLogsState,
                            autoReplyRulesState = autoReplyRulesState,
                            blocksState = blocksState,
                            highQuality3D = localPrefs.highQuality3D,
                            notificationsEnabled = localPrefs.notificationsEnabled,
                            ringtoneId = localPrefs.ringtoneId,
                            onCopyUid = { vm.notifyMessage("Copied your BLUE UID!") },
                            onSaveProfile = { name, bio, avatar, priv -> vm.updateProfile(name, bio, avatar, priv) },
                            onToggleHighQuality3D = { vm.setHighQuality3D(it) },
                            onToggleNotifications = { vm.setNotificationsEnabled(it) },
                            onSelectRingtone = { vm.setRingtone(it) },
                            onTestRingingScreen = { isVideo -> vm.triggerIncomingRingingDemo(isVideo) },
                            onSaveAwayMode = { enabled, msg -> vm.setAwayMode(enabled, msg) },
                            onDraftAwayWithAi = { cb -> vm.draftAwayMessageWithAi(cb) },
                            onAddAutoReplyRule = { kw, reply -> vm.addAutoReplyRule(kw, reply) },
                            onToggleAutoReplyRule = { id, en -> vm.toggleAutoReplyRule(id, en) },
                            onDeleteAutoReplyRule = { id -> vm.deleteAutoReplyRule(id) },
                            onRevokeDevice = { vm.revokeDevice(it) },
                            onBlockUid = { uid, reason -> vm.blockUid(uid, reason) },
                            onUnblockUser = { vm.unblockUser(it) },
                            onGenerateBackupJson = { vm.generateBackupJson() },
                            onRestoreBackupJson = { vm.restoreFromBackupJson(it) },
                            onOpenAutoBot = { showAutoBotSubscreen = true },
                            onNotifyFeedback = { vm.notifyMessage(it) },
                            onSignedOut = {}
                        )
                    }
                }
            }
        }
    }

    if (tokenGatePrompt) {
        AlertDialog(
            onDismissRequest = { vm.dismissTokenGatePrompt() },
            title = { Text("Insufficient Tokens") },
            text = {
                Text("Sending messages costs 10 tokens, voice notes cost 25, and calls cost 100. Visit the Wallet tab to complete the 3 reward links and claim 500,000 tokens!")
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.dismissTokenGatePrompt()
                        selectedTab = 2
                    }
                ) {
                    Text("Open Wallet")
                }
            },
            dismissButton = {
                TextButton(onClick = { vm.dismissTokenGatePrompt() }) {
                    Text("Later")
                }
            }
        )
    }
}

package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AutoBotRepository
import com.example.data.BiueRepository
import com.example.data.LocalAppPrefs
import com.example.data.PreferencesStore
import com.example.model.AudienceMode
import com.example.model.AuthLog
import com.example.model.AutoBotChatItem
import com.example.model.AutoReplyRule
import com.example.model.AvatarPrivacy
import com.example.model.BlockRecord
import com.example.model.CallSessionState
import com.example.model.Channel
import com.example.model.ChannelPost
import com.example.model.ChatMessage
import com.example.model.ContactRecord
import com.example.model.Conversation
import com.example.model.StatusStory
import com.example.model.TokenCosts
import com.example.model.TokenLinkProgress
import com.example.model.TokenTransaction
import com.example.model.UserDevice
import com.example.model.UserProfile
import com.example.util.BackupJsonHelper
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

private const val TAG = "BiueViewModel"
private const val STOP_TIMEOUT_MS = 5000L

@OptIn(ExperimentalCoroutinesApi::class)
class BiueViewModel(
    private val repository: BiueRepository,
    private val autoBotRepo: AutoBotRepository,
    private val prefsStore: PreferencesStore,
    val currentUserId: String
) : ViewModel() {

    private fun <T> Flow<T>.toSafeUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Stream error ($label)", root)
                emit(UiState.Error(root.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeProfile(currentUserId).toSafeUiState("profile")

    val contactsState: StateFlow<UiState<List<ContactRecord>>> =
        repository.observeContacts(currentUserId).toSafeUiState("contacts")

    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        repository.observeConversations(currentUserId).toSafeUiState("conversations")

    val statusesState: StateFlow<UiState<List<StatusStory>>> =
        repository.observeStatuses(currentUserId).toSafeUiState("statuses")

    val channelsState: StateFlow<UiState<List<Channel>>> =
        repository.observeChannels().toSafeUiState("channels")

    val linkProgressState: StateFlow<UiState<TokenLinkProgress>> =
        repository.observeLinkProgress(currentUserId).toSafeUiState("link progress")

    val tokenTransactionsState: StateFlow<UiState<List<TokenTransaction>>> =
        repository.observeTokenTransactions(currentUserId).toSafeUiState("token transactions")

    val devicesState: StateFlow<UiState<List<UserDevice>>> =
        repository.observeDevices(currentUserId).toSafeUiState("devices")

    val authLogsState: StateFlow<UiState<List<AuthLog>>> =
        repository.observeAuthLogs(currentUserId).toSafeUiState("auth logs")

    val autoReplyRulesState: StateFlow<UiState<List<AutoReplyRule>>> =
        repository.observeAutoReplyRules(currentUserId).toSafeUiState("auto-reply rules")

    val blocksState: StateFlow<UiState<List<BlockRecord>>> =
        repository.observeBlocks(currentUserId).toSafeUiState("blocks")

    val localPrefs: StateFlow<LocalAppPrefs> = prefsStore.prefsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = LocalAppPrefs()
    )

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    val activeMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        _activeConversationId.flatMapLatest { convId ->
            if (convId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeMessages(convId, currentUserId)
        }.toSafeUiState("messages")

    private val _activeChannelId = MutableStateFlow<String?>(null)
    val activeChannelPostsState: StateFlow<UiState<List<ChannelPost>>> =
        _activeChannelId.flatMapLatest { channelId ->
            if (channelId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeChannelPosts(channelId)
        }.toSafeUiState("channel posts")

    private val _unlockedChatIds = MutableStateFlow<Set<String>>(emptySet())
    val unlockedChatIds: StateFlow<Set<String>> = _unlockedChatIds.asStateFlow()

    private val _activeCallSession = MutableStateFlow<CallSessionState?>(null)
    val activeCallSession: StateFlow<CallSessionState?> = _activeCallSession.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _tokenGatePromptVisible = MutableStateFlow(false)
    val tokenGatePromptVisible: StateFlow<Boolean> = _tokenGatePromptVisible.asStateFlow()

    // Auto Bot multi-turn state
    private val aiHistory = mutableListOf<Content>()
    private val _autoBotMessages = MutableStateFlow(
        listOf(
            AutoBotChatItem(
                id = "welcome",
                fromBot = true,
                text = "Biue Auto Bot online. I've synced your BLUE-XXXXXX UID and logged your device session. Ask me anything or try /uid, /tokens, /help, or /away-draft.",
                timestampLabel = "Now"
            )
        )
    )
    val autoBotMessages: StateFlow<List<AutoBotChatItem>> = _autoBotMessages.asStateFlow()

    private val _autoBotBusy = MutableStateFlow(false)
    val autoBotBusy: StateFlow<Boolean> = _autoBotBusy.asStateFlow()

    init {
        viewModelScope.launch {
            val result = repository.ensureUserBootstrapped()
            result.onSuccess { profile ->
                _autoBotMessages.value = listOf(
                    AutoBotChatItem(
                        id = "welcome_${profile.biueUid}",
                        fromBot = true,
                        text = "Welcome ${profile.displayName}! Your permanent Biue UID is ${profile.biueUid}. " +
                            "Use it to connect with friends, and visit the Wallet tab to claim 500,000 tokens. Try /uid, /tokens, or /help.",
                        timestampLabel = currentTimeLabel()
                    )
                )
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Failed to initialize profile."
            }
        }
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun notifyMessage(msg: String) {
        _feedbackMessage.value = msg
    }

    fun dismissTokenGatePrompt() {
        _tokenGatePromptVisible.value = false
    }

    fun openConversation(convId: String?) {
        _activeConversationId.value = convId
    }

    fun openChannel(channelId: String?) {
        _activeChannelId.value = channelId
    }

    fun markChatUnlocked(convId: String) {
        _unlockedChatIds.value = _unlockedChatIds.value + convId
    }

    fun addFriendByUid(uid: String, alias: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            repository.addFriendByBiueUid(uid, alias)
                .onSuccess { contact ->
                    _feedbackMessage.value = "Added ${contact.effectiveName} (${contact.contactBiueUid})!"
                    onSuccess()
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Could not add UID."
                }
        }
    }

    fun updateContactAlias(contactUserId: String, alias: String) {
        viewModelScope.launch {
            repository.updateContactSettings(contactUserId = contactUserId, customAlias = alias)
                .onSuccess { _feedbackMessage.value = "Saved friend nickname." }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to save alias." }
        }
    }

    fun updateChatLock(contactUserId: String, locked: Boolean, pin: String) {
        viewModelScope.launch {
            repository.updateContactSettings(
                contactUserId = contactUserId,
                chatLocked = locked,
                chatPin = if (locked) pin else ""
            ).onSuccess {
                _feedbackMessage.value = if (locked) "Chat locked with 4-digit PIN." else "Chat lock removed."
            }.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "Invalid PIN."
            }
        }
    }

    fun updateChatWallpaper(contactUserId: String, wallpaperId: String) {
        viewModelScope.launch {
            repository.updateContactSettings(contactUserId = contactUserId, wallpaperId = wallpaperId)
                .onSuccess { _feedbackMessage.value = "Chat background updated." }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to set wallpaper." }
        }
    }

    fun toggleMuteContact(contactUserId: String, muted: Boolean) {
        viewModelScope.launch {
            repository.updateContactSettings(contactUserId = contactUserId, muted = muted)
                .onSuccess { _feedbackMessage.value = if (muted) "Chat muted." else "Chat unmuted." }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to update mute." }
        }
    }

    fun createGroup(title: String, description: String, selectedMemberIds: List<String>, adminsOnlyPost: Boolean, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.createGroupConversation(title, description, selectedMemberIds, adminsOnlyPost)
                .onSuccess {
                    _feedbackMessage.value = "Group created (max 500 members)."
                    onDone()
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not create group." }
        }
    }

    fun addGroupMemberByUid(convId: String, biueUid: String) {
        viewModelScope.launch {
            repository.addGroupMemberByBiueUid(convId, biueUid)
                .onSuccess { _feedbackMessage.value = "Member added to group!" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to add member." }
        }
    }

    fun updateGroupSettings(convId: String, title: String, description: String, adminsOnlyPost: Boolean) {
        viewModelScope.launch {
            repository.updateGroupSettings(convId, title, description, adminsOnlyPost)
                .onSuccess { _feedbackMessage.value = "Group settings updated." }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to update group." }
        }
    }

    fun sendMessage(conversation: Conversation, msgType: String, body: String, voiceDurationSec: Long = 0L, onSuccess: () -> Unit = {}) {
        val profile = (profileState.value as? UiState.Success)?.data
        if (profile == null) {
            _feedbackMessage.value = "Profile still loading..."
            return
        }
        viewModelScope.launch {
            repository.sendGatedMessage(conversation, profile, msgType, body, voiceDurationSec)
                .onSuccess { onSuccess() }
                .onFailure { err ->
                    val msg = err.localizedMessage.orEmpty()
                    if (msg.startsWith("TOKEN_GATE:")) {
                        _tokenGatePromptVisible.value = true
                    } else {
                        _feedbackMessage.value = msg.ifBlank { "Failed to send message." }
                    }
                }
        }
    }

    fun reactToMessage(convId: String, msgId: String, emoji: String) {
        viewModelScope.launch {
            repository.reactToMessage(convId, msgId, emoji)
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Reaction failed." }
        }
    }

    fun startCall(conversation: Conversation, peerName: String, peerUid: String, isVideo: Boolean) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        if (profile.tokenBalance < TokenCosts.START_CALL) {
            _tokenGatePromptVisible.value = true
            return
        }
        viewModelScope.launch {
            val label = if (isVideo) "Started 3D video call" else "Started voice call"
            repository.sendGatedMessage(
                conversation = conversation,
                senderProfile = profile,
                msgType = if (isVideo) "call_video" else "call_voice",
                body = label
            ).onSuccess {
                _activeCallSession.value = CallSessionState(
                    conversationId = conversation.id,
                    peerName = peerName,
                    peerBiueUid = peerUid,
                    isVideo = isVideo,
                    isIncomingRinging = false,
                    isConnected = true
                )
            }.onFailure { err ->
                if (err.localizedMessage.orEmpty().startsWith("TOKEN_GATE:")) {
                    _tokenGatePromptVisible.value = true
                } else {
                    _feedbackMessage.value = err.localizedMessage ?: "Call failed."
                }
            }
        }
    }

    fun triggerIncomingRingingDemo(isVideo: Boolean) {
        _activeCallSession.value = CallSessionState(
            conversationId = "demo_ring",
            peerName = "Biue Spatial Call",
            peerBiueUid = "BLUE-RING3D",
            isVideo = isVideo,
            isIncomingRinging = true,
            isConnected = false
        )
    }

    fun acceptIncomingCall() {
        _activeCallSession.value = _activeCallSession.value?.copy(
            isIncomingRinging = false,
            isConnected = true
        )
    }

    fun endCall() {
        _activeCallSession.value = null
    }

    // --- WALLET & REWARD LINKS ---
    fun markRewardLinkDone(index: Int) {
        viewModelScope.launch {
            repository.markLinkCompleted(index)
                .onSuccess { _feedbackMessage.value = "Link $index verified!" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not update link progress." }
        }
    }

    fun claim500kTokens() {
        val devVerify = localPrefs.value.devTestVerifyEnabled
        viewModelScope.launch {
            repository.claimLinkReward(devVerify)
                .onSuccess { balance ->
                    _feedbackMessage.value = "Credited +500,000 tokens! New balance: $balance"
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Claim failed."
                }
        }
    }

    fun setDevTestVerify(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.setDevTestVerifyEnabled(enabled)
        }
    }

    // --- STATUS & CHANNELS ---
    fun postStatus(caption: String, accentTheme: String, audienceMode: AudienceMode, selectedFriendIds: List<String>, onDone: () -> Unit) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        val allFriends = (contactsState.value as? UiState.Success)?.data.orEmpty().map { it.contactUserId }
        viewModelScope.launch {
            repository.postStatus(profile, caption, accentTheme, audienceMode, selectedFriendIds, allFriends)
                .onSuccess {
                    _feedbackMessage.value = "24h Status published!"
                    onDone()
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to post status." }
        }
    }

    fun markStatusViewed(statusId: String) {
        viewModelScope.launch { repository.incrementStatusView(statusId) }
    }

    fun createChannel(title: String, description: String, handle: String, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.createChannel(title, description, handle)
                .onSuccess {
                    _feedbackMessage.value = "Channel created!"
                    onDone()
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to create channel." }
        }
    }

    fun toggleJoinChannel(channel: Channel) {
        viewModelScope.launch {
            repository.toggleJoinChannel(channel)
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not update membership." }
        }
    }

    fun postChannelBroadcast(channel: Channel, body: String, onDone: () -> Unit) {
        val name = (profileState.value as? UiState.Success)?.data?.displayName ?: "Owner"
        viewModelScope.launch {
            repository.postToChannel(channel, name, body)
                .onSuccess {
                    _feedbackMessage.value = "Broadcast sent!"
                    onDone()
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to post broadcast." }
        }
    }

    // --- SETTINGS & SYSTEM ---
    fun updateProfile(displayName: String, bio: String, avatarPreset: String, avatarPrivacy: AvatarPrivacy) {
        val biueUid = (profileState.value as? UiState.Success)?.data?.biueUid.orEmpty()
        viewModelScope.launch {
            repository.updateProfile(displayName, bio, avatarPreset, avatarPrivacy, biueUid)
                .onSuccess { _feedbackMessage.value = "Profile & privacy saved." }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Save failed." }
        }
    }

    fun setHighQuality3D(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.setHighQuality3D(enabled)
            repository.updateUserPreferences(highQuality3D = enabled)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setNotificationsEnabled(enabled) }
    }

    fun setRingtone(ringtoneId: String) {
        viewModelScope.launch {
            prefsStore.setRingtoneId(ringtoneId)
            repository.updateUserPreferences(ringtoneId = ringtoneId)
            _feedbackMessage.value = "Ringtone updated."
        }
    }

    fun setAwayMode(enabled: Boolean, message: String) {
        viewModelScope.launch {
            repository.updateUserPreferences(awayModeEnabled = enabled, awayMessage = message)
                .onSuccess { _feedbackMessage.value = if (enabled) "Auto Chat Away Mode ON." else "Auto Chat Away Mode OFF." }
        }
    }

    fun addAutoReplyRule(keyword: String, replyText: String) {
        viewModelScope.launch {
            repository.addAutoReplyRule(keyword, replyText)
                .onSuccess { _feedbackMessage.value = "Auto-reply rule added." }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Failed to add rule." }
        }
    }

    fun toggleAutoReplyRule(ruleId: String, enabled: Boolean) {
        viewModelScope.launch { repository.toggleAutoReplyRule(ruleId, enabled) }
    }

    fun deleteAutoReplyRule(ruleId: String) {
        viewModelScope.launch { repository.deleteAutoReplyRule(ruleId) }
    }

    fun revokeDevice(deviceId: String) {
        val biueUid = (profileState.value as? UiState.Success)?.data?.biueUid.orEmpty()
        viewModelScope.launch {
            repository.revokeDevice(deviceId, biueUid)
                .onSuccess { _feedbackMessage.value = "Device session revoked." }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Could not revoke device." }
        }
    }

    fun blockUid(biueUid: String, reason: String) {
        viewModelScope.launch {
            repository.blockUid(biueUid, reason)
                .onSuccess { _feedbackMessage.value = "Blocked $biueUid." }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Block failed." }
        }
    }

    fun unblockUser(blockedUserId: String) {
        viewModelScope.launch {
            repository.unblockUser(blockedUserId)
                .onSuccess { _feedbackMessage.value = "User unblocked." }
        }
    }

    fun generateBackupJson(): String {
        val profile = (profileState.value as? UiState.Success)?.data
        val contacts = (contactsState.value as? UiState.Success)?.data.orEmpty()
        val conversations = (conversationsState.value as? UiState.Success)?.data.orEmpty()
        val rules = (autoReplyRulesState.value as? UiState.Success)?.data.orEmpty()
        return BackupJsonHelper.exportToJson(profile, contacts, conversations, rules)
    }

    fun restoreFromBackupJson(jsonString: String) {
        viewModelScope.launch {
            try {
                val payload = BackupJsonHelper.parseBackup(jsonString)
                val biueUid = (profileState.value as? UiState.Success)?.data?.biueUid.orEmpty()
                repository.updateProfile(
                    displayName = payload.displayName,
                    bio = payload.bio,
                    avatarPreset = (profileState.value as? UiState.Success)?.data?.avatarPreset ?: "cobalt",
                    avatarPrivacy = AvatarPrivacy.safeValueOf(payload.avatarPrivacy),
                    biueUid = biueUid
                )
                repository.updateUserPreferences(
                    highQuality3D = payload.highQuality3D,
                    ringtoneId = payload.ringtoneId,
                    awayModeEnabled = payload.awayModeEnabled,
                    awayMessage = payload.awayMessage
                )
                prefsStore.setHighQuality3D(payload.highQuality3D)
                prefsStore.setRingtoneId(payload.ringtoneId)
                payload.rules.forEach { (kw, reply) ->
                    repository.addAutoReplyRule(kw, reply)
                }
                _feedbackMessage.value = "Restored settings & ${payload.rules.size} rules (${payload.contactCount} contacts in backup)."
            } catch (e: Exception) {
                _feedbackMessage.value = "Invalid backup JSON: ${e.localizedMessage}"
            }
        }
    }

    // --- AUTO BOT & GEMINI AI ---
    fun sendAutoBotMessage(input: String) {
        val clean = input.trim()
        if (clean.isBlank() || _autoBotBusy.value) return
        val profile = (profileState.value as? UiState.Success)?.data
        val userMsgId = UUID.randomUUID().toString()
        _autoBotMessages.value = _autoBotMessages.value + AutoBotChatItem(
            id = userMsgId,
            fromBot = false,
            text = clean,
            timestampLabel = currentTimeLabel()
        )

        // Instant local command routing
        val instant = when (clean.lowercase()) {
            "/uid" -> "Your permanent Biue UID is **${profile?.biueUid ?: "Assigning..."}**. Share this UID with friends so they can add you."
            "/tokens" -> "Token Balance: **${profile?.tokenBalance ?: 0L}** tokens. Complete the 3 rewarded links in Wallet to claim **500,000 tokens**."
            "/help" -> "Commands: /uid (view your UID), /tokens (wallet status), /status (account & 3D engine status), /away-draft (AI away message), or ask me anything!"
            "/status" -> "Account: ${profile?.displayName ?: "User"} | 3D Mode: ${if (localPrefs.value.highQuality3D) "High Quality 3D" else "Battery Saver 2D"} | Away Mode: ${if (profile?.awayModeEnabled == true) "ON" else "OFF"}"
            else -> null
        }

        if (instant != null) {
            _autoBotMessages.value = _autoBotMessages.value + AutoBotChatItem(
                id = UUID.randomUUID().toString(),
                fromBot = true,
                text = instant,
                timestampLabel = currentTimeLabel()
            )
            return
        }

        // Stream response via Firebase AI Logic (gemini-4-hydrogen -> gemini-3.5-flash-lite failover)
        val prompt = if (clean.equals("/away-draft", ignoreCase = true)) {
            "Draft 3 creative, friendly short away-mode auto-reply messages for my Biue Chat profile."
        } else {
            clean
        }

        val botMsgId = UUID.randomUUID().toString()
        _autoBotMessages.value = _autoBotMessages.value + AutoBotChatItem(
            id = botMsgId,
            fromBot = true,
            text = "Thinking...",
            timestampLabel = currentTimeLabel()
        )
        _autoBotBusy.value = true

        viewModelScope.launch {
            try {
                var finalReply = ""
                autoBotRepo.streamReply(aiHistory.toList(), prompt).collect { partial ->
                    finalReply = partial
                    _autoBotMessages.value = _autoBotMessages.value.map { item ->
                        if (item.id == botMsgId) item.copy(text = partial) else item
                    }
                }
                if (finalReply.isNotBlank()) {
                    aiHistory.add(content("user") { text(prompt) })
                    aiHistory.add(content("model") { text(finalReply) })
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Auto Bot timed out", e)
                _autoBotMessages.value = _autoBotMessages.value.map { item ->
                    if (item.id == botMsgId) item.copy(text = "Auto Bot timed out. Please try again.") else item
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Auto Bot failed", e)
                _autoBotMessages.value = _autoBotMessages.value.map { item ->
                    if (item.id == botMsgId) {
                        item.copy(text = "Auto Bot error: ${e.localizedMessage ?: "Unable to reach Gemini AI."}")
                    } else item
                }
            } finally {
                _autoBotBusy.value = false
            }
        }
    }

    fun draftAwayMessageWithAi(onDrafted: (String) -> Unit) {
        viewModelScope.launch {
            autoBotRepo.draftSmartAwayReply("busy in a meeting or resting, back soon")
                .onSuccess { onDrafted(it) }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "AI draft failed." }
        }
    }

    private fun currentTimeLabel(): String =
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
}

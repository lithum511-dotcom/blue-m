package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AvatarPrivacy(val label: String) {
    EVERYONE("Everyone"),
    CONTACTS("Contacts Only"),
    HIDDEN("Only Me");

    companion object {
        fun safeValueOf(raw: String?): AvatarPrivacy =
            entries.firstOrNull { it.name == raw } ?: EVERYONE
    }
}

enum class AudienceMode(val label: String) {
    ALL_FRIENDS("All Friends"),
    SELECTED_FRIENDS("Selected Friends");

    companion object {
        fun safeValueOf(raw: String?): AudienceMode =
            entries.firstOrNull { it.name == raw } ?: ALL_FRIENDS
    }
}

enum class RingtonePreset(val id: String, val label: String, val subtitle: String) {
    COSMIC_PULSE("cosmic_pulse", "Cosmic Pulse", "Layered sapphire synth wave"),
    SAPPHIRE_CHIME("sapphire_chime", "Sapphire Chime", "Crisp resonant glass tone"),
    ELECTRIC_WAVE("electric_wave", "Electric Wave", "High-energy dual pulse"),
    SILENT_VIBRATE("silent_vibrate", "Silent Vibrate", "Haptic pulse only");

    companion object {
        fun safeById(id: String?): RingtonePreset =
            entries.firstOrNull { it.id == id } ?: COSMIC_PULSE
    }
}

enum class WallpaperPreset(val id: String, val label: String) {
    DEFAULT("default", "Midnight Cobalt"),
    NEBULA("nebula", "3D Nebula Waves"),
    PRISM("prism", "Crystal Prism"),
    AURORA("aurora", "Arctic Aurora");

    companion object {
        fun safeById(id: String?): WallpaperPreset =
            entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

object TokenCosts {
    const val SEND_TEXT = 10L
    const val SEND_VOICE = 25L
    const val START_CALL = 100L
    const val REWARD_AMOUNT = 500_000L
    const val COOLDOWN_HOURS = 24L

    const val LINK_1 = "https://uplcm.com/4/12381511"
    const val LINK_2 = "https://uplcm.com/4/12381510"
    const val LINK_3 = "https://uplcm.com/4/12401961"
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val biueUid: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarPreset: String = "cobalt",
    val avatarPrivacy: String = AvatarPrivacy.EVERYONE.name,
    val tokenBalance: Long = 0L,
    val banned: Boolean = false,
    val awayModeEnabled: Boolean = false,
    val awayMessage: String = "I'm away right now. Auto-reply from Biue Chat.",
    val ringtoneId: String = RingtonePreset.COSMIC_PULSE.id,
    val highQuality3D: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UidDirectoryEntry(
    @DocumentId val id: String = "",
    val biueUid: String = "",
    val ownerUserId: String = "",
    val displayName: String = "",
    val avatarPreset: String = "cobalt",
    val avatarPrivacy: String = AvatarPrivacy.EVERYONE.name,
    val banned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ContactRecord(
    @DocumentId val id: String = "",
    val contactUserId: String = "",
    val contactBiueUid: String = "",
    val displayName: String = "",
    val customAlias: String = "",
    val avatarPreset: String = "cobalt",
    val chatLocked: Boolean = false,
    val chatPin: String = "",
    val wallpaperId: String = WallpaperPreset.DEFAULT.id,
    val muted: Boolean = false,
    val blocked: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val effectiveName: String
        get() = customAlias.ifBlank { displayName }
}

@Keep
@IgnoreExtraProperties
data class AuthLog(
    @DocumentId val id: String = "",
    val eventType: String = "",
    val biueUid: String = "",
    val deviceLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TokenLinkProgress(
    @DocumentId val id: String = "",
    val link1Done: Boolean = false,
    val link2Done: Boolean = false,
    val link3Done: Boolean = false,
    val devBypassUsed: Boolean = false,
    val claimCount: Long = 0L,
    val lastClaimedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val allLinksComplete: Boolean
        get() = link1Done && link2Done && link3Done
}

@Keep
@IgnoreExtraProperties
data class TokenTransaction(
    @DocumentId val id: String = "",
    val txType: String = "",
    val amount: Long = 0L,
    val description: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserDevice(
    @DocumentId val id: String = "",
    val deviceName: String = "",
    val platform: String = "",
    val activeSession: Boolean = true,
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AutoReplyRule(
    @DocumentId val id: String = "",
    val keyword: String = "",
    val replyText: String = "",
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlockRecord(
    @DocumentId val id: String = "",
    val blockedUserId: String = "",
    val blockedBiueUid: String = "",
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val convType: String = "direct",
    val title: String = "",
    val description: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val adminsOnlyPost: Boolean = false,
    val lastMessagePreview: String = "",
    val lastMessageSenderId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        const val MAX_GROUP_MEMBERS = 500
    }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val senderId: String = "",
    val senderBiueUid: String = "",
    val senderName: String = "",
    val msgType: String = "text",
    val body: String = "",
    val voiceDurationSec: Long = 0L,
    val reactionEmoji: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Channel(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val handle: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val memberCount: Long = 1L,
    val publicChannel: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChannelPost(
    @DocumentId val id: String = "",
    val channelId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val body: String = "",
    val publicChannel: Boolean = true,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StatusStory(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorBiueUid: String = "",
    val authorName: String = "",
    val caption: String = "",
    val accentTheme: String = "sapphire",
    val audienceMode: String = AudienceMode.ALL_FRIENDS.name,
    val visibleToUids: List<String> = emptyList(),
    val viewCount: Long = 0L,
    val expiresAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class AutoBotChatItem(
    val id: String,
    val fromBot: Boolean,
    val text: String,
    val timestampLabel: String
)

data class CallSessionState(
    val conversationId: String,
    val peerName: String,
    val peerBiueUid: String,
    val isVideo: Boolean,
    val isIncomingRinging: Boolean,
    val isConnected: Boolean = false
)

package com.example.data

import android.content.Context
import android.os.Build
import com.example.R
import com.example.model.AudienceMode
import com.example.model.AuthLog
import com.example.model.AutoReplyRule
import com.example.model.AvatarPrivacy
import com.example.model.BlockRecord
import com.example.model.Channel
import com.example.model.ChannelPost
import com.example.model.ChatMessage
import com.example.model.ContactRecord
import com.example.model.Conversation
import com.example.model.RingtonePreset
import com.example.model.StatusStory
import com.example.model.TokenCosts
import com.example.model.TokenLinkProgress
import com.example.model.TokenTransaction
import com.example.model.UidDirectoryEntry
import com.example.model.UserDevice
import com.example.model.UserProfile
import com.example.model.WallpaperPreset
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.UUID
import kotlin.random.Random

class BiueRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun generateBiueUid(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val suffix = (1..6).map { chars[Random.nextInt(chars.length)] }.joinToString("")
        return "BLUE-$suffix"
    }

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { UUID.randomUUID().toString() }

    private fun deviceLabel(): String =
        "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}".take(75)

    // --- ONBOARDING: AUTO BOT UID PROVISIONING & AUTH LOGGING ---
    suspend fun ensureUserBootstrapped(): Result<UserProfile> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val userRef = db.collection("users").document(uid)
        return try {
            val snap = userRef.get().await()
            val deviceId = sanitizeId("android_${Build.MODEL}_${uid.take(6)}")
            val deviceRef = userRef.collection("devices").document(deviceId)

            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(userId = uid)
                // Record login event & active device heartbeat
                userRef.collection("auth_logs").document().set(
                    mapOf(
                        "eventType" to "LOGIN",
                        "biueUid" to existing.biueUid,
                        "deviceLabel" to deviceLabel(),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (deviceRef.get().await().exists()) {
                    deviceRef.update(
                        mapOf(
                            "deviceName" to deviceLabel(),
                            "platform" to "Android ${Build.VERSION.RELEASE}",
                            "activeSession" to true,
                            "lastActiveAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    deviceRef.set(
                        mapOf(
                            "deviceName" to deviceLabel(),
                            "platform" to "Android ${Build.VERSION.RELEASE}",
                            "activeSession" to true,
                            "lastActiveAt" to FieldValue.serverTimestamp(),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                return Result.success(existing)
            }

            val biueUid = generateBiueUid()
            val rawName = auth.currentUser?.displayName?.trim().orEmpty()
                .ifBlank { auth.currentUser?.email?.substringBefore("@").orEmpty() }
                .ifBlank { "Biue Explorer" }
                .take(50)

            val profilePayload = mapOf(
                "userId" to uid,
                "biueUid" to biueUid,
                "displayName" to rawName,
                "bio" to "Connected on Biue Chat",
                "avatarPreset" to "cobalt",
                "avatarPrivacy" to AvatarPrivacy.EVERYONE.name,
                "tokenBalance" to 0L,
                "banned" to false,
                "awayModeEnabled" to false,
                "awayMessage" to "I'm away right now. Auto-reply from Biue Chat.",
                "ringtoneId" to RingtonePreset.COSMIC_PULSE.id,
                "highQuality3D" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            userRef.set(profilePayload).await()

            // Register in public UID directory (zero PII)
            db.collection("uid_directory").document(biueUid).set(
                mapOf(
                    "biueUid" to biueUid,
                    "ownerUserId" to uid,
                    "displayName" to rawName,
                    "avatarPreset" to "cobalt",
                    "avatarPrivacy" to AvatarPrivacy.EVERYONE.name,
                    "banned" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Auto Bot logs UID issuance
            userRef.collection("auth_logs").document().set(
                mapOf(
                    "eventType" to "UID_ISSUED",
                    "biueUid" to biueUid,
                    "deviceLabel" to deviceLabel(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Initialize link reward tracker
            userRef.collection("token_link_progress").document("current").set(
                mapOf(
                    "link1Done" to false,
                    "link2Done" to false,
                    "link3Done" to false,
                    "devBypassUsed" to false,
                    "claimCount" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Register active device
            deviceRef.set(
                mapOf(
                    "deviceName" to deviceLabel(),
                    "platform" to "Android ${Build.VERSION.RELEASE}",
                    "activeSession" to true,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Seed default Biue Official channel if absent
            val officialChannelRef = db.collection("channels").document("biue_official_feed")
            if (!officialChannelRef.get().await().exists()) {
                officialChannelRef.set(
                    mapOf(
                        "title" to "Biue Official",
                        "description" to "3D visual drops, token reward alerts, and feature updates.",
                        "handle" to "@biue-official",
                        "ownerId" to uid,
                        "memberUids" to listOf(uid),
                        "memberCount" to 1L,
                        "publicChannel" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                officialChannelRef.collection("posts").document("welcome_drop").set(
                    mapOf(
                        "channelId" to "biue_official_feed",
                        "authorId" to uid,
                        "authorName" to "Biue Auto Bot",
                        "body" to "Welcome to Biue Chat! Share your BLUE-XXXXXX UID to connect, unlock 500,000 tokens in your Wallet, and test the 3D Video Stage.",
                        "publicChannel" to true,
                        "memberUids" to listOf(uid),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val createdSnap = userRef.get().await()
            Result.success(
                createdSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(userId = uid, biueUid = biueUid, displayName = rawName)
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    // --- REALTIME STREAMS ---
    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        )
    }

    fun observeContacts(userId: String): Flow<List<ContactRecord>> = flow {
        emitAll(
            db.collection("users").document(userId).collection("contacts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ContactRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.effectiveName.lowercase() }
                }
        )
    }

    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        emitAll(
            db.collection("conversations")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    fun observeMessages(convId: String, userId: String): Flow<List<ChatMessage>> = flow {
        emitAll(
            db.collection("conversations").document(convId).collection("messages")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    fun observeStatuses(userId: String): Flow<List<StatusStory>> = flow {
        emitAll(
            db.collection("statuses")
                .whereArrayContains("visibleToUids", userId)
                .snapshots()
                .map { snap ->
                    val now = Timestamp.now()
                    snap.toObjects(StatusStory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { story -> (story.expiresAt ?: now) >= now }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    fun observeChannels(): Flow<List<Channel>> = flow {
        emitAll(
            db.collection("channels")
                .whereEqualTo("publicChannel", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Channel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.memberCount }
                }
        )
    }

    fun observeChannelPosts(channelId: String): Flow<List<ChannelPost>> = flow {
        emitAll(
            db.collection("channels").document(channelId).collection("posts")
                .whereEqualTo("publicChannel", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChannelPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    fun observeLinkProgress(userId: String): Flow<TokenLinkProgress> = flow {
        emitAll(
            db.collection("users").document(userId)
                .collection("token_link_progress").document("current")
                .snapshots()
                .map {
                    it.toObject(TokenLinkProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: TokenLinkProgress()
                }
        )
    }

    fun observeTokenTransactions(userId: String): Flow<List<TokenTransaction>> = flow {
        emitAll(
            db.collection("users").document(userId).collection("token_transactions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(TokenTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    fun observeDevices(userId: String): Flow<List<UserDevice>> = flow {
        emitAll(
            db.collection("users").document(userId).collection("devices")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserDevice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastActiveAt ?: Timestamp(0, 0) }
                }
        )
    }

    fun observeAuthLogs(userId: String): Flow<List<AuthLog>> = flow {
        emitAll(
            db.collection("users").document(userId).collection("auth_logs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AuthLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    fun observeAutoReplyRules(userId: String): Flow<List<AutoReplyRule>> = flow {
        emitAll(
            db.collection("users").document(userId).collection("auto_reply_rules")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AutoReplyRule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    fun observeBlocks(userId: String): Flow<List<BlockRecord>> = flow {
        emitAll(
            db.collection("users").document(userId).collection("blocks")
                .snapshots()
                .map { snap ->
                    snap.toObjects(BlockRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    // --- FRIEND ADD BY UID & CONTACTS ---
    suspend fun addFriendByBiueUid(targetUidRaw: String, customAlias: String): Result<ContactRecord> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val normalized = targetUidRaw.trim().uppercase()
        if (!normalized.matches(Regex("^BLUE-[A-Z0-9]{6}$"))) {
            return Result.failure(IllegalArgumentException("Enter a valid UID in format BLUE-XXXXXX."))
        }
        return try {
            val dirSnap = db.collection("uid_directory").document(normalized).get().await()
            if (!dirSnap.exists()) {
                return Result.failure(IllegalStateException("No Biue Chat account found for $normalized."))
            }
            val entry = dirSnap.toObject(UidDirectoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Invalid UID directory entry."))
            if (entry.ownerUserId == uid) {
                return Result.failure(IllegalArgumentException("You cannot add your own UID as a friend."))
            }
            if (entry.banned) {
                return Result.failure(IllegalStateException("This UID is currently banned."))
            }

            val myProfileSnap = db.collection("users").document(uid).get().await()
            val myProfile = myProfileSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Profile not ready."))

            val cleanAlias = customAlias.trim().take(50)
            val contactRef = db.collection("users").document(uid).collection("contacts").document(entry.ownerUserId)
            val payload = mapOf(
                "contactUserId" to entry.ownerUserId,
                "contactBiueUid" to entry.biueUid,
                "displayName" to entry.displayName,
                "customAlias" to cleanAlias,
                "avatarPreset" to entry.avatarPreset,
                "chatLocked" to false,
                "chatPin" to "",
                "wallpaperId" to WallpaperPreset.DEFAULT.id,
                "muted" to false,
                "blocked" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            contactRef.set(payload).await()

            // Create or ensure deterministic 1-on-1 direct conversation
            val sortedPair = listOf(uid, entry.ownerUserId).sorted()
            val convId = sanitizeId("dm_${sortedPair[0]}_${sortedPair[1]}")
            val convRef = db.collection("conversations").document(convId)
            if (!convRef.get().await().exists()) {
                convRef.set(
                    mapOf(
                        "convType" to "direct",
                        "title" to (cleanAlias.ifBlank { entry.displayName }),
                        "description" to "${myProfile.biueUid} ↔ ${entry.biueUid}",
                        "ownerId" to uid,
                        "memberUids" to sortedPair,
                        "adminUids" to sortedPair,
                        "adminsOnlyPost" to false,
                        "lastMessagePreview" to "Connected via ${entry.biueUid}",
                        "lastMessageSenderId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val saved = contactRef.get().await()
                .toObject(ContactRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: ContactRecord(contactUserId = entry.ownerUserId, contactBiueUid = entry.biueUid, displayName = entry.displayName, customAlias = cleanAlias)
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "uid_directory/$normalized")
            Result.failure(e)
        }
    }

    suspend fun updateContactSettings(
        contactUserId: String,
        customAlias: String? = null,
        chatLocked: Boolean? = null,
        chatPin: String? = null,
        wallpaperId: String? = null,
        muted: Boolean? = null
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docPath = "users/$uid/contacts/$contactUserId"
        return try {
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            customAlias?.let { updates["customAlias"] = it.trim().take(50) }
            chatLocked?.let { updates["chatLocked"] = it }
            chatPin?.let {
                if (it.isNotEmpty()) require(it.matches(Regex("^[0-9]{4}$"))) { "PIN must be 4 digits." }
                updates["chatPin"] = it
            }
            wallpaperId?.let { updates["wallpaperId"] = it.take(500) }
            muted?.let { updates["muted"] = it }
            db.document(docPath).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- PROFILE & PRIVACY ---
    suspend fun updateProfile(
        displayName: String,
        bio: String,
        avatarPreset: String,
        avatarPrivacy: AvatarPrivacy,
        biueUid: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanName = displayName.trim().take(50)
        if (cleanName.isBlank()) return Result.failure(IllegalArgumentException("Display name cannot be empty."))
        val cleanBio = bio.trim().take(200)
        val cleanAvatar = avatarPreset.trim().take(500)
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "bio" to cleanBio,
                    "avatarPreset" to cleanAvatar,
                    "avatarPrivacy" to avatarPrivacy.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (biueUid.isNotBlank()) {
                db.collection("uid_directory").document(biueUid).update(
                    mapOf(
                        "displayName" to cleanName,
                        "avatarPreset" to cleanAvatar,
                        "avatarPrivacy" to avatarPrivacy.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateUserPreferences(
        highQuality3D: Boolean? = null,
        ringtoneId: String? = null,
        awayModeEnabled: Boolean? = null,
        awayMessage: String? = null
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            highQuality3D?.let { updates["highQuality3D"] = it }
            ringtoneId?.let { updates["ringtoneId"] = it.take(40) }
            awayModeEnabled?.let { updates["awayModeEnabled"] = it }
            awayMessage?.let { updates["awayMessage"] = it.trim().take(240) }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    // --- TOKEN GATE & REWARDED LINK FLOW ---
    /**
     * Marks a rewarded link step (1..3) as visited in the user's Firestore progress tracker.
     * Production hardening note: replace direct client progress flags with a signed
     * server-side callback (Cloud Functions / HTTPS endpoint) from uplcm.com postback
     * webhooks before toggling `link1Done..link3Done` so reward claims are cryptographically verified.
     */
    suspend fun markLinkCompleted(linkIndex: Int): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val field = when (linkIndex) {
            1 -> "link1Done"
            2 -> "link2Done"
            3 -> "link3Done"
            else -> return Result.failure(IllegalArgumentException("Invalid link index"))
        }
        val ref = db.collection("users").document(uid).collection("token_link_progress").document("current")
        return try {
            ref.update(
                mapOf(
                    field to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    /**
     * Atomically verifies completion of all 3 reward links + 24h cooldown inside a Firestore
     * transaction (`db.runTransaction`), credits +500,000 tokens, resets link flags, and records
     * a `REWARD_CLAIM` ledger entry. For strict anti-tamper enforcement in production, move this
     * transaction into a Callable Cloud Function and restrict `tokenBalance` client writes in `firestore.rules`.
     */
    suspend fun claimLinkReward(devTestVerify: Boolean): Result<Long> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val userRef = db.collection("users").document(uid)
        val progressRef = userRef.collection("token_link_progress").document("current")
        val txRef = userRef.collection("token_transactions").document()

        return try {
            val newBalance = db.runTransaction { transaction ->
                val userSnap = transaction.get(userRef)
                val progSnap = transaction.get(progressRef)

                val currentBalance = userSnap.getLong("tokenBalance") ?: 0L
                val link1 = progSnap.getBoolean("link1Done") ?: false
                val link2 = progSnap.getBoolean("link2Done") ?: false
                val link3 = progSnap.getBoolean("link3Done") ?: false
                val lastClaimed = progSnap.getTimestamp("lastClaimedAt")
                val claimCount = progSnap.getLong("claimCount") ?: 0L

                if (!devTestVerify && !(link1 && link2 && link3)) {
                    throw IllegalStateException("Complete all 3 rewarded links first to claim 500,000 tokens.")
                }

                if (!devTestVerify && lastClaimed != null) {
                    val cooldownMs = TokenCosts.COOLDOWN_HOURS * 3600_000L
                    val elapsed = Date().time - lastClaimed.toDate().time
                    if (elapsed < cooldownMs) {
                        val hoursLeft = ((cooldownMs - elapsed) / 3600_000L) + 1
                        throw IllegalStateException("Reward cooldown active. Next claim available in ~${hoursLeft}h.")
                    }
                }

                val updatedBalance = currentBalance + TokenCosts.REWARD_AMOUNT
                transaction.update(
                    userRef,
                    mapOf(
                        "tokenBalance" to updatedBalance,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                transaction.update(
                    progressRef,
                    mapOf(
                        "link1Done" to false,
                        "link2Done" to false,
                        "link3Done" to false,
                        "devBypassUsed" to devTestVerify,
                        "claimCount" to (claimCount + 1L),
                        "lastClaimedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                transaction.set(
                    txRef,
                    mapOf(
                        "txType" to "REWARD_CLAIM",
                        "amount" to TokenCosts.REWARD_AMOUNT,
                        "description" to if (devTestVerify) "Dev/Test Verified 500K reward claim" else "Completed 3 Biue reward links",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                updatedBalance
            }.await()
            Result.success(newBalance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, progressRef.path)
            Result.failure(e)
        }
    }

    // --- CONVERSATIONS, GROUPS (MAX 500), & TOKEN-GATED MESSAGING ---
    suspend fun createGroupConversation(
        title: String,
        description: String,
        memberUids: List<String>,
        adminsOnlyPost: Boolean
    ): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.isBlank()) return Result.failure(IllegalArgumentException("Group name cannot be empty."))
        val distinctMembers = (listOf(uid) + memberUids).distinct()
        if (distinctMembers.size > Conversation.MAX_GROUP_MEMBERS) {
            return Result.failure(IllegalArgumentException("Groups are limited to ${Conversation.MAX_GROUP_MEMBERS} members."))
        }
        return try {
            val convRef = db.collection("conversations").document()
            convRef.set(
                mapOf(
                    "convType" to "group",
                    "title" to cleanTitle,
                    "description" to description.trim().take(280),
                    "ownerId" to uid,
                    "memberUids" to distinctMembers,
                    "adminUids" to listOf(uid),
                    "adminsOnlyPost" to adminsOnlyPost,
                    "lastMessagePreview" to "Group created (${distinctMembers.size}/500 members)",
                    "lastMessageSenderId" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(convRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "conversations")
            Result.failure(e)
        }
    }

    suspend fun addGroupMemberByBiueUid(convId: String, targetBiueUid: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val normalized = targetBiueUid.trim().uppercase()
        if (!normalized.matches(Regex("^BLUE-[A-Z0-9]{6}$"))) {
            return Result.failure(IllegalArgumentException("Enter a valid BLUE-XXXXXX UID."))
        }
        return try {
            val dirSnap = db.collection("uid_directory").document(normalized).get().await()
            val entry = dirSnap.toObject(UidDirectoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("UID $normalized not found."))
            val convRef = db.collection("conversations").document(convId)
            val convSnap = convRef.get().await()
            val conv = convSnap.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Group not found."))
            if (uid !in conv.adminUids) {
                return Result.failure(IllegalStateException("Only group admins can add members."))
            }
            if (entry.ownerUserId in conv.memberUids) {
                return Result.failure(IllegalStateException("User is already in this group."))
            }
            if (conv.memberUids.size >= Conversation.MAX_GROUP_MEMBERS) {
                return Result.failure(IllegalStateException("Group has reached the 500-member limit."))
            }
            convRef.update(
                mapOf(
                    "memberUids" to (conv.memberUids + entry.ownerUserId),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$convId")
            Result.failure(e)
        }
    }

    suspend fun updateGroupSettings(
        convId: String,
        title: String,
        description: String,
        adminsOnlyPost: Boolean
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("conversations").document(convId).update(
                mapOf(
                    "title" to title.trim().take(80),
                    "description" to description.trim().take(280),
                    "adminsOnlyPost" to adminsOnlyPost,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$convId")
            Result.failure(e)
        }
    }

    suspend fun sendGatedMessage(
        conversation: Conversation,
        senderProfile: UserProfile,
        msgType: String,
        body: String,
        voiceDurationSec: Long = 0L
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (senderProfile.banned) {
            return Result.failure(IllegalStateException("Your account is restricted by moderation."))
        }
        if (conversation.convType == "group" && conversation.adminsOnlyPost && uid !in conversation.adminUids) {
            return Result.failure(IllegalStateException("Only group admins can post in this group."))
        }
        val cleanBody = body.trim().take(2000)
        if (cleanBody.isBlank()) return Result.failure(IllegalArgumentException("Message cannot be empty."))

        val cost = when (msgType) {
            "voice" -> TokenCosts.SEND_VOICE
            "call_voice", "call_video" -> TokenCosts.START_CALL
            else -> TokenCosts.SEND_TEXT
        }

        val userRef = db.collection("users").document(uid)
        val convRef = db.collection("conversations").document(conversation.id)
        val msgRef = convRef.collection("messages").document()
        val txRef = userRef.collection("token_transactions").document()

        return try {
            db.runTransaction { transaction ->
                val userSnap = transaction.get(userRef)
                val balance = userSnap.getLong("tokenBalance") ?: 0L
                if (balance < cost) {
                    throw IllegalStateException("TOKEN_GATE: Need $cost tokens (Balance: $balance). Claim 500,000 tokens in your Wallet.")
                }
                val newBalance = balance - cost
                transaction.update(
                    userRef,
                    mapOf(
                        "tokenBalance" to newBalance,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                transaction.set(
                    msgRef,
                    mapOf(
                        "memberUids" to conversation.memberUids,
                        "senderId" to uid,
                        "senderBiueUid" to senderProfile.biueUid,
                        "senderName" to senderProfile.displayName,
                        "msgType" to msgType,
                        "body" to cleanBody,
                        "voiceDurationSec" to voiceDurationSec.coerceIn(0, 300),
                        "reactionEmoji" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val preview = when (msgType) {
                    "voice" -> "Voice message (${voiceDurationSec}s)"
                    "call_video" -> "Started 3D video call"
                    "call_voice" -> "Started voice call"
                    else -> cleanBody
                }.take(190)
                transaction.update(
                    convRef,
                    mapOf(
                        "lastMessagePreview" to preview,
                        "lastMessageSenderId" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val txType = when (msgType) {
                    "voice" -> "VOICE_NOTE"
                    "call_voice", "call_video" -> "CALL_START"
                    else -> "MESSAGE_SEND"
                }
                transaction.set(
                    txRef,
                    mapOf(
                        "txType" to txType,
                        "amount" to -cost,
                        "description" to "Sent $msgType in ${conversation.title.take(30)}",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun reactToMessage(convId: String, msgId: String, emoji: String): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val docPath = "conversations/$convId/messages/$msgId"
        return try {
            db.document(docPath).update(
                mapOf(
                    "reactionEmoji" to emoji.take(16),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- STATUSES (24H TTL & VISIBILITY) ---
    suspend fun postStatus(
        profile: UserProfile,
        caption: String,
        accentTheme: String,
        audienceMode: AudienceMode,
        selectedFriendUserIds: List<String>,
        allFriendUserIds: List<String>
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanCaption = caption.trim().take(280)
        if (cleanCaption.isBlank()) return Result.failure(IllegalArgumentException("Status caption cannot be empty."))
        val visible = if (audienceMode == AudienceMode.ALL_FRIENDS) {
            (listOf(uid) + allFriendUserIds).distinct().take(500)
        } else {
            (listOf(uid) + selectedFriendUserIds).distinct().take(500)
        }
        val expiresAt = Timestamp(Date(System.currentTimeMillis() + 24 * 3600_000L))
        return try {
            db.collection("statuses").document().set(
                mapOf(
                    "authorId" to uid,
                    "authorBiueUid" to profile.biueUid,
                    "authorName" to profile.displayName,
                    "caption" to cleanCaption,
                    "accentTheme" to accentTheme.take(30),
                    "audienceMode" to audienceMode.name,
                    "visibleToUids" to visible,
                    "viewCount" to 0L,
                    "expiresAt" to expiresAt,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "statuses")
            Result.failure(e)
        }
    }

    suspend fun incrementStatusView(statusId: String): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("statuses").document(statusId).update(
                mapOf(
                    "viewCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "statuses/$statusId")
            Result.failure(e)
        }
    }

    // --- CHANNELS ---
    suspend fun createChannel(title: String, description: String, handleRaw: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanTitle = title.trim().take(80)
        if (cleanTitle.isBlank()) return Result.failure(IllegalArgumentException("Channel title is required."))
        val handle = handleRaw.trim().let { if (it.startsWith("@")) it else "@$it" }
            .replace(Regex("[^@a-zA-Z0-9_\\-]"), "")
            .take(40)
        if (handle.length < 2) return Result.failure(IllegalArgumentException("Enter a valid @handle."))
        return try {
            db.collection("channels").document().set(
                mapOf(
                    "title" to cleanTitle,
                    "description" to description.trim().take(280),
                    "handle" to handle,
                    "ownerId" to uid,
                    "memberUids" to listOf(uid),
                    "memberCount" to 1L,
                    "publicChannel" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "channels")
            Result.failure(e)
        }
    }

    suspend fun toggleJoinChannel(channel: Channel): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val joined = uid in channel.memberUids
        val updatedMembers = if (joined) channel.memberUids - uid else (channel.memberUids + uid).distinct()
        val delta = if (joined) -1L else 1L
        return try {
            db.collection("channels").document(channel.id).update(
                mapOf(
                    "memberUids" to updatedMembers.ifEmpty { listOf(channel.ownerId) },
                    "memberCount" to (channel.memberCount + delta).coerceAtLeast(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "channels/${channel.id}")
            Result.failure(e)
        }
    }

    suspend fun postToChannel(channel: Channel, authorName: String, body: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (channel.ownerId != uid) {
            return Result.failure(IllegalStateException("Only the channel owner can broadcast posts."))
        }
        val cleanBody = body.trim().take(2000)
        if (cleanBody.isBlank()) return Result.failure(IllegalArgumentException("Broadcast text cannot be empty."))
        return try {
            db.collection("channels").document(channel.id).collection("posts").document().set(
                mapOf(
                    "channelId" to channel.id,
                    "authorId" to uid,
                    "authorName" to authorName.take(60),
                    "body" to cleanBody,
                    "publicChannel" to channel.publicChannel,
                    "memberUids" to channel.memberUids,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "channels/${channel.id}/posts")
            Result.failure(e)
        }
    }

    // --- SETTINGS: DEVICES, AUTO-REPLY RULES, BLOCKS & BANS ---
    suspend fun revokeDevice(deviceId: String, biueUid: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("users").document(uid).collection("devices").document(deviceId).delete().await()
            if (biueUid.isNotBlank()) {
                db.collection("users").document(uid).collection("auth_logs").document().set(
                    mapOf(
                        "eventType" to "DEVICE_REVOKED",
                        "biueUid" to biueUid,
                        "deviceLabel" to deviceId.take(80),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/devices/$deviceId")
            Result.failure(e)
        }
    }

    suspend fun addAutoReplyRule(keyword: String, replyText: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val kw = keyword.trim().take(40)
        val reply = replyText.trim().take(300)
        if (kw.isBlank() || reply.isBlank()) {
            return Result.failure(IllegalArgumentException("Keyword and reply text are required."))
        }
        return try {
            db.collection("users").document(uid).collection("auto_reply_rules").document().set(
                mapOf(
                    "keyword" to kw,
                    "replyText" to reply,
                    "enabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$uid/auto_reply_rules")
            Result.failure(e)
        }
    }

    suspend fun toggleAutoReplyRule(ruleId: String, enabled: Boolean): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("users").document(uid).collection("auto_reply_rules").document(ruleId)
                .update(mapOf("enabled" to enabled, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/auto_reply_rules/$ruleId")
            Result.failure(e)
        }
    }

    suspend fun deleteAutoReplyRule(ruleId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("users").document(uid).collection("auto_reply_rules").document(ruleId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/auto_reply_rules/$ruleId")
            Result.failure(e)
        }
    }

    suspend fun blockUid(biueUidRaw: String, reason: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val normalized = biueUidRaw.trim().uppercase()
        if (!normalized.matches(Regex("^BLUE-[A-Z0-9]{6}$"))) {
            return Result.failure(IllegalArgumentException("Enter a valid BLUE-XXXXXX UID."))
        }
        return try {
            val dirSnap = db.collection("uid_directory").document(normalized).get().await()
            val targetOwnerId = dirSnap.getString("ownerUserId") ?: sanitizeId(normalized)
            db.collection("users").document(uid).collection("blocks").document(targetOwnerId).set(
                mapOf(
                    "blockedUserId" to targetOwnerId,
                    "blockedBiueUid" to normalized,
                    "reason" to reason.trim().take(160).ifBlank { "Blocked by user" },
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            // Also mark contact blocked if present
            val contactRef = db.collection("users").document(uid).collection("contacts").document(targetOwnerId)
            if (contactRef.get().await().exists()) {
                contactRef.update(mapOf("blocked" to true, "updatedAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/blocks")
            Result.failure(e)
        }
    }

    suspend fun unblockUser(blockedUserId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("users").document(uid).collection("blocks").document(blockedUserId).delete().await()
            val contactRef = db.collection("users").document(uid).collection("contacts").document(blockedUserId)
            if (contactRef.get().await().exists()) {
                contactRef.update(mapOf("blocked" to false, "updatedAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/blocks/$blockedUserId")
            Result.failure(e)
        }
    }
}

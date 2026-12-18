package com.example.util

import com.example.model.AutoReplyRule
import com.example.model.ContactRecord
import com.example.model.Conversation
import com.example.model.UserProfile
import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
    val displayName: String,
    val bio: String,
    val avatarPrivacy: String,
    val ringtoneId: String,
    val awayModeEnabled: Boolean,
    val awayMessage: String,
    val highQuality3D: Boolean,
    val ruleCount: Int,
    val contactCount: Int,
    val conversationCount: Int,
    val rules: List<Pair<String, String>>
)

object BackupJsonHelper {
    fun exportToJson(
        profile: UserProfile?,
        contacts: List<ContactRecord>,
        conversations: List<Conversation>,
        rules: List<AutoReplyRule>
    ): String {
        val root = JSONObject()
        root.put("app", "Biue Chat")
        root.put("version", 1)
        root.put("exportedAtMillis", System.currentTimeMillis())

        val profileObj = JSONObject().apply {
            put("biueUid", profile?.biueUid.orEmpty())
            put("displayName", profile?.displayName.orEmpty())
            put("bio", profile?.bio.orEmpty())
            put("avatarPrivacy", profile?.avatarPrivacy ?: "EVERYONE")
            put("ringtoneId", profile?.ringtoneId ?: "cosmic_pulse")
            put("awayModeEnabled", profile?.awayModeEnabled ?: false)
            put("awayMessage", profile?.awayMessage.orEmpty())
            put("highQuality3D", profile?.highQuality3D ?: true)
        }
        root.put("profile", profileObj)

        val contactsArr = JSONArray()
        contacts.forEach { c ->
            contactsArr.put(
                JSONObject().apply {
                    put("contactBiueUid", c.contactBiueUid)
                    put("displayName", c.displayName)
                    put("customAlias", c.customAlias)
                    put("wallpaperId", c.wallpaperId)
                    put("muted", c.muted)
                    put("chatLocked", c.chatLocked)
                }
            )
        }
        root.put("contacts", contactsArr)

        val convArr = JSONArray()
        conversations.forEach { conv ->
            convArr.put(
                JSONObject().apply {
                    put("id", conv.id)
                    put("convType", conv.convType)
                    put("title", conv.title)
                    put("memberCount", conv.memberUids.size)
                    put("lastMessagePreview", conv.lastMessagePreview)
                }
            )
        }
        root.put("conversations", convArr)

        val rulesArr = JSONArray()
        rules.forEach { r ->
            rulesArr.put(
                JSONObject().apply {
                    put("keyword", r.keyword)
                    put("replyText", r.replyText)
                    put("enabled", r.enabled)
                }
            )
        }
        root.put("autoReplyRules", rulesArr)
        return root.toString(2)
    }

    fun parseBackup(jsonString: String): BackupPayload {
        val root = JSONObject(jsonString)
        val p = root.optJSONObject("profile") ?: JSONObject()
        val rulesArr = root.optJSONArray("autoReplyRules") ?: JSONArray()
        val parsedRules = mutableListOf<Pair<String, String>>()
        for (i in 0 until rulesArr.length()) {
            val item = rulesArr.optJSONObject(i) ?: continue
            val kw = item.optString("keyword").trim()
            val reply = item.optString("replyText").trim()
            if (kw.isNotEmpty() && reply.isNotEmpty()) {
                parsedRules.add(kw to reply)
            }
        }
        return BackupPayload(
            displayName = p.optString("displayName").ifBlank { "Biue User" },
            bio = p.optString("bio"),
            avatarPrivacy = p.optString("avatarPrivacy").ifBlank { "EVERYONE" },
            ringtoneId = p.optString("ringtoneId").ifBlank { "cosmic_pulse" },
            awayModeEnabled = p.optBoolean("awayModeEnabled", false),
            awayMessage = p.optString("awayMessage"),
            highQuality3D = p.optBoolean("highQuality3D", true),
            ruleCount = rulesArr.length(),
            contactCount = root.optJSONArray("contacts")?.length() ?: 0,
            conversationCount = root.optJSONArray("conversations")?.length() ?: 0,
            rules = parsedRules
        )
    }
}

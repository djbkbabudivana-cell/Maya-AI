package com.babudivana.maya.utils

import android.content.Context
import android.net.Uri
import com.babudivana.maya.database.ChatMessageEntity
import com.babudivana.maya.database.ConversationEntity
import com.babudivana.maya.database.MayaDatabase
import com.babudivana.maya.database.MemoryEntity
import com.babudivana.maya.database.ProfileEntity
import com.babudivana.maya.database.TaskRecordEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class BackupSummary(
    val memoriesCount: Int,
    val conversationsCount: Int,
    val messagesCount: Int,
    val tasksCount: Int,
    val hasProfile: Boolean
)

class BackupManager(private val database: MayaDatabase) {

    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        val root = JSONObject()
        root.put("app", "Maya AI")
        root.put("developer", "Babu Divana rtx")
        root.put("schemaVersion", 1)
        root.put("exportedAt", System.currentTimeMillis())

        val profile = database.profileDao().getProfileOnce()
        if (profile != null) {
            root.put(
                "profile",
                JSONObject().apply {
                    put("fullName", profile.fullName)
                    put("nickname", profile.nickname)
                    put("email", profile.email)
                    put("phone", profile.phone)
                    put("city", profile.city)
                    put("occupation", profile.occupation)
                    put("birthday", profile.birthday)
                    put("bio", profile.bio)
                    put("preferredGreeting", profile.preferredGreeting)
                }
            )
        }

        val memoriesArr = JSONArray()
        database.memoryDao().getAllMemoriesOnce().forEach { mem ->
            memoriesArr.put(
                JSONObject().apply {
                    put("title", mem.title)
                    put("content", mem.content)
                    put("category", mem.category)
                    put("isImportant", mem.isImportant)
                    put("createdAt", mem.createdAt)
                    put("updatedAt", mem.updatedAt)
                }
            )
        }
        root.put("memories", memoriesArr)

        val convArr = JSONArray()
        database.chatDao().getAllConversationsOnce().forEach { c ->
            convArr.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("title", c.title)
                    put("createdAt", c.createdAt)
                    put("updatedAt", c.updatedAt)
                    put("messageCount", c.messageCount)
                }
            )
        }
        root.put("conversations", convArr)

        val msgArr = JSONArray()
        database.chatDao().getAllMessagesOnce().forEach { m ->
            msgArr.put(
                JSONObject().apply {
                    put("conversationId", m.conversationId)
                    put("role", m.role)
                    put("content", m.content)
                    put("brainSource", m.brainSource)
                    put("taskId", m.taskId ?: JSONObject.NULL)
                    put("taskStatus", m.taskStatus ?: JSONObject.NULL)
                    put("isError", m.isError)
                    put("timestamp", m.timestamp)
                }
            )
        }
        root.put("messages", msgArr)

        val tasksArr = JSONArray()
        database.taskDao().getAllTasksOnce().forEach { t ->
            tasksArr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("command", t.command)
                    put("status", t.status)
                    put("plannedActionsJson", t.plannedActionsJson)
                    put("executedActionsJson", t.executedActionsJson)
                    put("actionResultsJson", t.actionResultsJson)
                    put("errors", t.errors)
                    put("summary", t.summary)
                    put("executionTimeMs", t.executionTimeMs)
                    put("brainSource", t.brainSource)
                    put("timestamp", t.timestamp)
                }
            )
        }
        root.put("tasks", tasksArr)

        root.toString(2)
    }

    suspend fun writeBackupToUri(context: Context, uri: Uri): Result<BackupSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val jsonText = exportBackupJson()
                val obj = JSONObject(jsonText)
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(jsonText.toByteArray(Charsets.UTF_8))
                } ?: error("Could not open selected file for writing.")
                BackupSummary(
                    memoriesCount = obj.optJSONArray("memories")?.length() ?: 0,
                    conversationsCount = obj.optJSONArray("conversations")?.length() ?: 0,
                    messagesCount = obj.optJSONArray("messages")?.length() ?: 0,
                    tasksCount = obj.optJSONArray("tasks")?.length() ?: 0,
                    hasProfile = obj.has("profile")
                )
            }
        }

    suspend fun restoreBackupFromUri(context: Context, uri: Uri): Result<BackupSummary> =
        withContext(Dispatchers.IO) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.use {
                    it.bufferedReader(Charsets.UTF_8).readText()
                } ?: error("Could not read backup file.")
                restoreFromJson(raw)
            }
        }

    suspend fun restoreFromJson(rawJson: String): BackupSummary = withContext(Dispatchers.IO) {
        val root = JSONObject(rawJson)
        var hasProfile = false
        root.optJSONObject("profile")?.let { p ->
            hasProfile = true
            database.profileDao().saveProfile(
                ProfileEntity(
                    id = 1,
                    fullName = p.optString("fullName"),
                    nickname = p.optString("nickname"),
                    email = p.optString("email"),
                    phone = p.optString("phone"),
                    city = p.optString("city"),
                    occupation = p.optString("occupation"),
                    birthday = p.optString("birthday"),
                    bio = p.optString("bio"),
                    preferredGreeting = p.optString("preferredGreeting", "Hello"),
                    updatedAt = System.currentTimeMillis()
                )
            )
        }

        val memoriesArr = root.optJSONArray("memories") ?: JSONArray()
        for (i in 0 until memoriesArr.length()) {
            val m = memoriesArr.getJSONObject(i)
            database.memoryDao().insertMemory(
                MemoryEntity(
                    title = m.optString("title"),
                    content = m.optString("content"),
                    category = m.optString("category", "Personal"),
                    isImportant = m.optBoolean("isImportant", false),
                    createdAt = m.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = m.optLong("updatedAt", System.currentTimeMillis())
                )
            )
        }

        val idMap = mutableMapOf<Long, Long>()
        val convArr = root.optJSONArray("conversations") ?: JSONArray()
        for (i in 0 until convArr.length()) {
            val c = convArr.getJSONObject(i)
            val oldId = c.optLong("id", i.toLong() + 1)
            val newId = database.chatDao().insertConversation(
                ConversationEntity(
                    title = c.optString("title", "Restored Chat"),
                    createdAt = c.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = c.optLong("updatedAt", System.currentTimeMillis()),
                    messageCount = c.optInt("messageCount", 0)
                )
            )
            idMap[oldId] = newId
        }

        val msgArr = root.optJSONArray("messages") ?: JSONArray()
        var restoredMsgs = 0
        for (i in 0 until msgArr.length()) {
            val m = msgArr.getJSONObject(i)
            val targetConvId = idMap[m.optLong("conversationId")] ?: continue
            database.chatDao().insertMessage(
                ChatMessageEntity(
                    conversationId = targetConvId,
                    role = m.optString("role", "user"),
                    content = m.optString("content"),
                    brainSource = m.optString("brainSource", "Offline"),
                    taskId = if (m.isNull("taskId")) null else m.optString("taskId"),
                    taskStatus = if (m.isNull("taskStatus")) null else m.optString("taskStatus"),
                    isError = m.optBoolean("isError", false),
                    timestamp = m.optLong("timestamp", System.currentTimeMillis())
                )
            )
            restoredMsgs++
        }

        val tasksArr = root.optJSONArray("tasks") ?: JSONArray()
        for (i in 0 until tasksArr.length()) {
            val t = tasksArr.getJSONObject(i)
            database.taskDao().insertTask(
                TaskRecordEntity(
                    id = t.optString("id"),
                    command = t.optString("command"),
                    status = t.optString("status", "COMPLETED"),
                    plannedActionsJson = t.optString("plannedActionsJson", "[]"),
                    executedActionsJson = t.optString("executedActionsJson", "[]"),
                    actionResultsJson = t.optString("actionResultsJson", "[]"),
                    errors = t.optString("errors"),
                    summary = t.optString("summary"),
                    executionTimeMs = t.optLong("executionTimeMs", 0L),
                    brainSource = t.optString("brainSource", "Offline"),
                    timestamp = t.optLong("timestamp", System.currentTimeMillis())
                )
            )
        }

        BackupSummary(
            memoriesCount = memoriesArr.length(),
            conversationsCount = convArr.length(),
            messagesCount = restoredMsgs,
            tasksCount = tasksArr.length(),
            hasProfile = hasProfile
        )
    }
}
